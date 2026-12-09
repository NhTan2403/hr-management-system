package vn.stu.mvp.contract;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.role.RoleRepository;

/** M3 Hợp đồng: vòng đời, quy tắc thời hạn / khung lương / chồng thời gian, đồng bộ hồ sơ, job hằng ngày, phân quyền. */
class ContractApiTest extends ApiTestSupport {

    @Autowired ContractRepository contracts;
    @Autowired ContractService service;
    @Autowired RoleRepository roles;
    @Autowired TransactionTemplate tx;

    String admin;
    LocalDate today;
    long dept;
    long position;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
        today = ContractService.today();
        dept = id(mvc.perform(as(json(post("/api/departments"),
                "{\"code\":\"%s\",\"name\":\"Phòng hợp đồng\"}".formatted(unique("HD"))), admin)).andReturn());
        position = id(mvc.perform(as(json(post("/api/positions"), """
                        {"code":"%s","name":"Chuyên viên","minSalary":10000000,"maxSalary":20000000,"departmentId":%d}"""
                        .formatted(unique("VT"), dept)), admin)).andExpect(status().isCreated()).andReturn());
    }

    long employee() throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), """
                        {"name":"Nhân viên hợp đồng","email":"%s","password":"%s","employeeCode":"%s","departmentId":%d,
                         "baseSalary":9000000}""".formatted(uniqueEmail(), USER_PASSWORD, unique("NVHD"), dept)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    String body(long userId, String type, LocalDate start, LocalDate end, long salary, String extra) {
        return """
                {"userId":%d,"type":"%s","positionId":%d,"startDate":"%s","endDate":%s,"salary":%d,"allowance":500000%s}"""
                .formatted(userId, type, position, start, end == null ? "null" : "\"" + end + "\"", salary,
                        extra == null ? "" : "," + extra);
    }

    long draft(long userId, String type, LocalDate start, LocalDate end, long salary) throws Exception {
        return id(mvc.perform(as(json(post("/api/contracts"), body(userId, type, start, end, salary, null)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void lifecycleFromDraftToActiveUpdatesProfileAndLocksSalary() throws Exception {
        long u = employee();
        // Bỏ trống số hợp đồng: hệ thống tự cấp HD<năm>-<số>
        long c = id(mvc.perform(as(json(post("/api/contracts"),
                        body(u, "PROBATION", today.minusDays(5), today.plusDays(54), 12000000, null)), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.contractNo").value(matchesPattern("HD\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.employee.id").value((int) u))
                .andExpect(jsonPath("$.applied").value(false))
                .andReturn());

        // Nháp sửa được
        mvc.perform(as(json(put("/api/contracts/" + c),
                        body(u, "PROBATION", today.minusDays(5), today.plusDays(54), 12500000, "\"note\":\"Thử việc 2 tháng\"")), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salary").value(12500000));

        // Kích hoạt: hiệu lực từ trước hôm nay nên lương, vị trí, loại nhân sự được chép vào hồ sơ ngay
        mvc.perform(as(json(put("/api/contracts/" + c + "/activate"), "{}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.signedDate").value(today.toString()))
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.daysLeft").value(54));
        mvc.perform(as(get("/api/users/" + u), admin))
                .andExpect(jsonPath("$.baseSalary").value(12500000))
                .andExpect(jsonPath("$.allowance").value(500000))
                .andExpect(jsonPath("$.position.id").value((int) position))
                .andExpect(jsonPath("$.employmentType").value("PROBATION"))
                .andExpect(jsonPath("$.contractManaged").value(true));

        // Hồ sơ không sửa tay lương được nữa; sửa thông tin khác (giữ nguyên lương) vẫn được
        String profile = """
                {"name":"%s","employeeCode":null,"departmentId":%d,"positionId":%d,"baseSalary":%d,"allowance":500000}""";
        mvc.perform(as(json(put("/api/users/" + u), profile.formatted("Nhân viên hợp đồng", dept, position, 15000000)), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("hợp đồng")));
        mvc.perform(as(json(put("/api/users/" + u), profile.formatted("Nhân viên đổi tên", dept, position, 12500000)), admin))
                .andExpect(status().isOk());

        // Hợp đồng đã ký: không sửa, không xóa
        mvc.perform(as(json(put("/api/contracts/" + c), body(u, "PROBATION", today, today.plusDays(10), 12000000, null)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/contracts/" + c), admin)).andExpect(status().isBadRequest());

        // Hợp đồng chính thức bắt đầu sau khi hết thử việc: kích hoạt được nhưng chưa chép vào hồ sơ
        long official = draft(u, "INDEFINITE", today.plusDays(55), null, 15000000);
        mvc.perform(as(json(put("/api/contracts/" + official + "/activate"), "{}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false));
        mvc.perform(as(get("/api/users/" + u), admin)).andExpect(jsonPath("$.baseSalary").value(12500000));

        // Nhân viên xem hợp đồng của mình (không thấy nháp)
        long draftOnly = draft(u, "FIXED_TERM", today.plusYears(5), today.plusYears(6), 15000000);
        String email = read(mvc.perform(as(get("/api/users/" + u), admin)).andReturn(), "$.email");
        String staff = read(login(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/me/contracts"), staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) draftOnly))));

        // Chấm dứt sớm thử việc: lý do ghi vào ghi chú
        mvc.perform(as(json(put("/api/contracts/" + c + "/terminate"), "{\"date\":\"%s\",\"reason\":\"Đạt thử việc sớm\"}"
                        .formatted(today)), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TERMINATED"))
                .andExpect(jsonPath("$.terminatedDate").value(today.toString()))
                .andExpect(jsonPath("$.note").value(containsString("Lý do chấm dứt: Đạt thử việc sớm")));
        mvc.perform(as(json(put("/api/contracts/" + c + "/terminate"), "{\"date\":\"%s\",\"reason\":\"Lần hai\"}"
                        .formatted(today)), admin))
                .andExpect(status().isBadRequest());

        // Nháp xóa được
        mvc.perform(as(delete("/api/contracts/" + draftOnly), admin)).andExpect(status().isNoContent());
    }

    @Test
    void validatesTermsSalaryPositionAndNumber() throws Exception {
        long u = employee();
        // Thiếu trường bắt buộc: lỗi theo từng ô
        mvc.perform(as(json(post("/api/contracts"), "{}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userId").exists())
                .andExpect(jsonPath("$.errors.type").exists())
                .andExpect(jsonPath("$.errors.startDate").exists())
                .andExpect(jsonPath("$.errors.salary").exists());
        // Không thời hạn mà có ngày hết hạn; có thời hạn mà thiếu / sai ngày hết hạn
        mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, today.plusYears(1), 12000000, null)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/contracts"), body(u, "FIXED_TERM", today, null, 12000000, null)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/contracts"), body(u, "FIXED_TERM", today, today.minusDays(1), 12000000, null)), admin))
                .andExpect(status().isBadRequest());
        // Thử việc tối đa 180 ngày, có thời hạn tối đa 36 tháng
        mvc.perform(as(json(post("/api/contracts"), body(u, "PROBATION", today, today.plusDays(180), 12000000, null)), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("180")));
        mvc.perform(as(json(post("/api/contracts"), body(u, "PROBATION", today, today.plusDays(179), 12000000, null)), admin))
                .andExpect(status().isCreated());
        mvc.perform(as(json(post("/api/contracts"), body(u, "FIXED_TERM", today, today.plusMonths(36).plusDays(1), 12000000, null)), admin))
                .andExpect(status().isBadRequest());
        // Lương ngoài khung của vị trí
        mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, null, 25000000, null)), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("khung lương")));
        // Vị trí của phòng khác
        long otherDept = id(mvc.perform(as(json(post("/api/departments"),
                "{\"code\":\"%s\",\"name\":\"Phòng khác\"}".formatted(unique("HD"))), admin)).andReturn());
        long otherPosition = id(mvc.perform(as(json(post("/api/positions"),
                "{\"code\":\"%s\",\"name\":\"Vị trí phòng khác\",\"departmentId\":%d}".formatted(unique("VT"), otherDept)), admin)).andReturn());
        mvc.perform(as(json(post("/api/contracts"), """
                        {"userId":%d,"type":"INDEFINITE","positionId":%d,"startDate":"%s","salary":12000000}"""
                        .formatted(u, otherPosition, today)), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Phòng khác")));
        // Số hợp đồng trùng (không phân biệt hoa thường)
        String no = unique("HDTEST-");
        mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, null, 12000000, "\"contractNo\":\"" + no + "\"")), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contractNo").value(no.toUpperCase()));
        mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, null, 12000000, "\"contractNo\":\"" + no.toLowerCase() + "\"")), admin))
                .andExpect(status().isConflict());
        // Nhân viên không tồn tại
        mvc.perform(as(json(post("/api/contracts"), body(999999999, "INDEFINITE", today, null, 12000000, null)), admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyOneActiveContractAtATime() throws Exception {
        long u = employee();
        long first = draft(u, "FIXED_TERM", today.minusMonths(1), today.plusMonths(11), 15000000);
        mvc.perform(as(json(put("/api/contracts/" + first + "/activate"), "{}"), admin)).andExpect(status().isOk());
        // Trùng thời gian với hợp đồng đang hiệu lực
        long overlap = draft(u, "INDEFINITE", today.plusMonths(6), null, 16000000);
        mvc.perform(as(json(put("/api/contracts/" + overlap + "/activate"), "{}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Trùng thời gian")));
        // Chấm dứt hợp đồng cũ trước ngày bắt đầu của hợp đồng mới thì kích hoạt được
        mvc.perform(as(json(put("/api/contracts/" + first + "/terminate"),
                        "{\"date\":\"%s\",\"reason\":\"Chuyển sang hợp đồng không thời hạn\"}".formatted(today.plusMonths(6).minusDays(1))), admin))
                .andExpect(status().isOk());
        mvc.perform(as(json(put("/api/contracts/" + overlap + "/activate"), "{}"), admin)).andExpect(status().isOk());
        // Ngày ký trong tương lai bị từ chối
        long later = draft(u, "FIXED_TERM", today.plusYears(10), today.plusYears(11), 15000000);
        mvc.perform(as(json(put("/api/contracts/" + later + "/activate"), "{\"signedDate\":\"%s\"}".formatted(today.plusDays(1))), admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dailyJobAppliesDueContractsAndExpiresOldOnes() throws Exception {
        long u = employee();
        long c = draft(u, "FIXED_TERM", today.plusDays(3), today.plusMonths(12), 14000000);
        mvc.perform(as(json(put("/api/contracts/" + c + "/activate"), "{}"), admin))
                .andExpect(jsonPath("$.applied").value(false));
        // Giả lập đã tới ngày hiệu lực
        tx.executeWithoutResult(s -> contracts.findById(c).orElseThrow().setStartDate(today.minusDays(1)));
        service.runDaily();
        mvc.perform(as(get("/api/contracts/" + c), admin)).andExpect(jsonPath("$.applied").value(true));
        mvc.perform(as(get("/api/users/" + u), admin))
                .andExpect(jsonPath("$.baseSalary").value(14000000))
                .andExpect(jsonPath("$.employmentType").value("FULL_TIME"))
                .andExpect(jsonPath("$.officialDate").value(today.minusDays(1).toString()));
        // Giả lập đã qua ngày hết hạn
        tx.executeWithoutResult(s -> contracts.findById(c).orElseThrow().setEndDate(today.minusDays(1)));
        service.runDaily();
        mvc.perform(as(get("/api/contracts/" + c), admin))
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.daysLeft").doesNotExist());
        // Chạy lại không đổi gì thêm
        Assertions.assertArrayEquals(new int[] {0, 0}, service.runDaily());
    }

    @Test
    void filtersStatsUncoveredAndResignation() throws Exception {
        long u = employee();
        // Chưa có hợp đồng: nằm trong danh sách "chưa có hợp đồng hiệu lực"
        mvc.perform(as(get("/api/contracts/uncovered?size=100&sort=name,asc"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[*].id", hasItem((int) u)));
        long before = ((Number) read(mvc.perform(as(get("/api/contracts/stats"), admin)).andReturn(), "$.expiringSoon")).longValue();

        long c = draft(u, "FIXED_TERM", today.minusMonths(11), today.plusDays(10), 15000000);
        mvc.perform(as(json(put("/api/contracts/" + c + "/activate"), "{}"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/contracts/uncovered?size=100"), admin))
                .andExpect(jsonPath("$.result[*].id", not(hasItem((int) u))));
        mvc.perform(as(get("/api/contracts/stats"), admin))
                .andExpect(jsonPath("$.expiringSoon").value((int) before + 1));
        mvc.perform(as(get("/api/contracts?view=EXPIRING&userId=" + u), admin))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].daysLeft").value(10));
        mvc.perform(as(get("/api/contracts?view=PROBATION&userId=" + u), admin)).andExpect(jsonPath("$.meta.total").value(0));
        mvc.perform(as(get("/api/contracts?departmentId=" + dept + "&userId=" + u), admin)).andExpect(jsonPath("$.meta.total").value(1));
        mvc.perform(as(get("/api/contracts?sort=salary,desc&keyword=nvhd"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/contracts?sort=note,asc"), admin)).andExpect(status().isBadRequest());

        // Nghỉ việc: hợp đồng đang hiệu lực chấm dứt theo ngày nghỉ; không lập hợp đồng mới được
        mvc.perform(as(json(put("/api/users/" + u + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Chuyển công tác\"}".formatted(today)), admin))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/contracts/" + c), admin))
                .andExpect(jsonPath("$.status").value("TERMINATED"))
                .andExpect(jsonPath("$.terminatedDate").value(today.toString()));
        mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, null, 12000000, null)), admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyHrManagesContracts() throws Exception {
        String user = newUserToken();
        mvc.perform(as(get("/api/contracts"), user)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/contracts/stats"), user)).andExpect(status().isForbidden());
        mvc.perform(as(json(post("/api/contracts"), "{}"), user)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/me/contracts"), user)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        // Trưởng phòng (MANAGER) không quản lý hợp đồng; Phòng nhân sự (HR) thì được
        String managerEmail = uniqueEmail();
        mvc.perform(as(json(post("/api/users"), "{\"name\":\"Trưởng phòng\",\"email\":\"%s\",\"password\":\"%s\",\"roleIds\":[%d]}"
                .formatted(managerEmail, USER_PASSWORD, roles.findByName("MANAGER").orElseThrow().getId())), admin))
                .andExpect(status().isCreated());
        String manager = read(login(managerEmail, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/contracts"), manager)).andExpect(status().isForbidden());

        String hrEmail = uniqueEmail();
        mvc.perform(as(json(post("/api/users"), "{\"name\":\"Nhân sự\",\"email\":\"%s\",\"password\":\"%s\",\"roleIds\":[%d]}"
                .formatted(hrEmail, USER_PASSWORD, roles.findByName("HR").orElseThrow().getId())), admin))
                .andExpect(status().isCreated());
        String hr = read(login(hrEmail, USER_PASSWORD), "$.accessToken");
        long u = employee();
        long c = id(mvc.perform(as(json(post("/api/contracts"), body(u, "INDEFINITE", today, null, 12000000, null)), hr))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(json(put("/api/contracts/" + c + "/activate"), "{}"), hr)).andExpect(status().isOk());
        mvc.perform(as(get("/api/contracts/stats"), hr)).andExpect(status().isOk());
    }
}
