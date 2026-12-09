package vn.stu.mvp.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.role.RoleRepository;

class DecisionApiTest extends ApiTestSupport {

    static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired
    RoleRepository roles;
    @Autowired
    CareerDecisionRepository decisions;
    @Autowired
    DecisionService service;

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long dept(String extra) throws Exception {
        String code = unique("QDP");
        return id(mvc.perform(as(json(post("/api/departments"), "{\"code\":\"%s\",\"name\":\"Phòng %s\"%s}"
                .formatted(code, code, extra)), admin)).andExpect(status().isCreated()).andReturn());
    }

    long position(Long deptId, int minM, int maxM) throws Exception {
        String code = unique("QDV");
        return id(mvc.perform(as(json(post("/api/positions"), "{\"code\":\"%s\",\"name\":\"Vị trí %s\",\"minSalary\":%d,\"maxSalary\":%d%s}"
                .formatted(code, code, minM * 1_000_000L, maxM * 1_000_000L, deptId == null ? "" : ",\"departmentId\":" + deptId)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    long employee(String fields) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"Nhân Viên QĐ\",\"email\":\"%s\",\"password\":\"%s\",\"startDate\":\"2024-01-02\",%s}"
                .formatted(uniqueEmail(), USER_PASSWORD, fields)), admin)).andExpect(status().isCreated()).andReturn());
    }

    String tokenOf(long userId) throws Exception {
        String email = read(mvc.perform(as(get("/api/users/" + userId), admin)).andReturn(), "$.email");
        return read(login(email, USER_PASSWORD), "$.accessToken");
    }

    String body(Long userId, String type, String extra, LocalDate eff) {
        return "{%s\"type\":\"%s\",%s\"effectiveDate\":\"%s\",\"reason\":\"Đánh giá cuối năm\"}"
                .formatted(userId == null ? "" : "\"userId\":" + userId + ",", type, extra.isEmpty() ? "" : extra + ",", eff);
    }

    long propose(String token, Long userId, String type, String extra, LocalDate eff) throws Exception {
        return id(mvc.perform(as(json(post("/api/decisions"), body(userId, type, extra, eff)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn());
    }

    /** Tăng lương hiệu lực hôm nay: duyệt là áp dụng ngay, cấp số, hồ sơ đổi lương, có trong lịch sử lương. */
    @Test
    void salaryIncreaseAppliesImmediately() throws Exception {
        long d = dept("");
        long p = position(d, 10, 20);
        long emp = employee("\"departmentId\":%d,\"positionId\":%d,\"baseSalary\":12000000".formatted(d, p));

        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":11000000", TODAY)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":25000000", TODAY)), admin))
                .andExpect(status().isBadRequest()); // ngoài khung lương
        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":14000000,\"newPositionId\":" + position(null, 5, 30), TODAY)), admin))
                .andExpect(status().isBadRequest()); // tăng lương không đổi vị trí
        long id = propose(admin, emp, "SALARY_INCREASE", "\"newSalary\":14000000", TODAY);
        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":15000000", TODAY)), admin))
                .andExpect(status().isConflict()); // đã có đề xuất cùng loại đang chờ
        mvc.perform(as(get("/api/decisions/" + id), admin))
                .andExpect(jsonPath("$.oldSalary").value(12000000))
                .andExpect(jsonPath("$.decisionNo").doesNotExist());

        mvc.perform(as(json(put("/api/decisions/" + id + "/approve"), "{\"note\":\"Đồng ý\"}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.decisionNo").value(org.hamcrest.Matchers.matchesPattern("QD\\d{4}-\\d{4}")));
        mvc.perform(as(get("/api/users/" + emp), admin)).andExpect(jsonPath("$.baseSalary").value(14000000));
        mvc.perform(as(get("/api/users/" + emp + "/salary-history"), admin))
                .andExpect(jsonPath("$[0].salary").value(14000000))
                .andExpect(jsonPath("$[0].source").value("DECISION"));
        mvc.perform(as(json(put("/api/decisions/" + id + "/approve"), "{}"), admin)).andExpect(status().isBadRequest());
        // Quyết định mới không được hiệu lực trước quyết định đã áp dụng
        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":15000000", TODAY.minusDays(1))), admin))
                .andExpect(status().isBadRequest());
    }

    /** Điều chuyển có ngày hiệu lực sau: duyệt xong chờ tới ngày, job áp dụng; vị trí phải hợp phòng mới. */
    @Test
    void transferWaitsForEffectiveDateAndChecksPosition() throws Exception {
        long company = id(mvc.perform(as(json(post("/api/companies"), "{\"name\":\"Công ty QĐ " + unique("") + "\"}"), admin)).andReturn());
        long from = dept("");
        long to = dept(",\"companyId\":" + company);
        long fromPos = position(from, 10, 20);
        long shared = position(null, 10, 20);
        long emp = employee("\"departmentId\":%d,\"positionId\":%d,\"baseSalary\":15000000".formatted(from, fromPos));
        LocalDate later = TODAY.plusDays(10);

        // Vị trí của phòng cũ không hợp với phòng mới
        mvc.perform(as(json(post("/api/decisions"), body(emp, "TRANSFER", "\"newDepartmentId\":" + to, later)), admin))
                .andExpect(status().isBadRequest());
        long id = propose(admin, emp, "TRANSFER", "\"newDepartmentId\":%d,\"newPositionId\":%d".formatted(to, shared), later);
        mvc.perform(as(json(put("/api/decisions/" + id + "/approve"), "{}"), admin))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(as(get("/api/users/" + emp), admin)).andExpect(jsonPath("$.department.id").value((int) from));

        // Tới ngày hiệu lực: job áp dụng
        CareerDecision d = decisions.findById(id).orElseThrow();
        d.setEffectiveDate(TODAY);
        decisions.saveAndFlush(d);
        assertThat(service.runDaily()).isGreaterThanOrEqualTo(1);
        mvc.perform(as(get("/api/users/" + emp), admin))
                .andExpect(jsonPath("$.department.id").value((int) to))
                .andExpect(jsonPath("$.position.id").value((int) shared))
                .andExpect(jsonPath("$.company.id").value((int) company));
        mvc.perform(as(get("/api/decisions/" + id), admin)).andExpect(jsonPath("$.status").value("APPLIED"));
    }

    @Test
    void ruleChecksForAppointmentDemotionHeadAndRejection() throws Exception {
        long d = dept("");
        long other = dept("");
        long p = position(d, 10, 40);
        long lead = position(d, 20, 40);
        long head = employee("\"departmentId\":%d,\"positionId\":%d,\"baseSalary\":25000000".formatted(d, p));
        mvc.perform(as(json(put("/api/departments/" + d), "{\"code\":\"%s\",\"name\":\"Phòng\",\"managerId\":%d}"
                .formatted(read(mvc.perform(as(get("/api/departments/" + d), admin)).andReturn(), "$.code"), head)), admin))
                .andExpect(status().isOk());
        // Trưởng phòng phải đổi trưởng phòng trước khi điều chuyển
        mvc.perform(as(json(post("/api/decisions"), body(head, "TRANSFER", "\"newDepartmentId\":" + other, TODAY)), admin))
                .andExpect(status().isBadRequest());
        // Bổ nhiệm phải đổi vị trí; giáng chức phải giảm lương
        mvc.perform(as(json(post("/api/decisions"), body(head, "APPOINTMENT", "\"newPositionId\":" + p, TODAY)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/decisions"), body(head, "DEMOTION", "\"newSalary\":26000000", TODAY)), admin))
                .andExpect(status().isBadRequest());
        long appoint = propose(admin, head, "APPOINTMENT", "\"newPositionId\":%d,\"newSalary\":30000000".formatted(lead), TODAY);
        // Từ chối phải có lý do
        mvc.perform(as(json(put("/api/decisions/" + appoint + "/reject"), "{}"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/decisions/" + appoint + "/reject"), "{\"note\":\"Chưa đủ thâm niên\"}"), admin))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.decisionNo").doesNotExist());
        long demote = propose(admin, head, "DEMOTION", "\"newSalary\":20000000", TODAY);
        mvc.perform(as(json(put("/api/decisions/" + demote + "/approve"), "{}"), admin)).andExpect(jsonPath("$.status").value("APPLIED"));
        mvc.perform(as(get("/api/users/" + head), admin)).andExpect(jsonPath("$.baseSalary").value(20000000));
    }

    /** Trưởng phòng đề xuất cho phòng mình, không duyệt, không thấy lương cũ; nhân viên tự đề xuất, rút đề xuất. */
    @Test
    void managerAndEmployeeProposals() throws Exception {
        long d = dept("");
        long p = position(d, 10, 30);
        long managerRole = roles.findByName("MANAGER").orElseThrow().getId();
        long manager = employee("\"departmentId\":%d,\"positionId\":%d,\"baseSalary\":25000000,\"roleIds\":[%d]".formatted(d, p, managerRole));
        String code = read(mvc.perform(as(get("/api/departments/" + d), admin)).andReturn(), "$.code");
        mvc.perform(as(json(put("/api/departments/" + d), "{\"code\":\"%s\",\"name\":\"Phòng\",\"managerId\":%d}".formatted(code, manager)), admin))
                .andExpect(status().isOk());
        long member = employee("\"departmentId\":%d,\"positionId\":%d,\"baseSalary\":12000000".formatted(d, p));
        long outsider = employee("\"baseSalary\":12000000");
        String mt = tokenOf(manager);
        String et = tokenOf(member);

        long id = propose(mt, member, "SALARY_INCREASE", "\"newSalary\":13500000", TODAY.plusDays(5));
        mvc.perform(as(get("/api/decisions/" + id), mt))
                .andExpect(jsonPath("$.oldSalary").doesNotExist())
                .andExpect(jsonPath("$.newSalary").value(13500000))
                .andExpect(jsonPath("$.salaryVisible").value(false));
        mvc.perform(as(json(post("/api/decisions"), body(outsider, "SALARY_INCREASE", "\"newSalary\":13000000", TODAY)), mt))
                .andExpect(status().isForbidden());
        mvc.perform(as(json(put("/api/decisions/" + id + "/approve"), "{}"), mt)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/decisions"), mt)).andExpect(jsonPath("$.meta.total").value(1));
        mvc.perform(as(get("/api/users/" + member + "/salary-history"), mt)).andExpect(status().isForbidden());

        // Nhân viên: không vào danh sách chung; tự đề xuất điều chuyển, xem, rút
        mvc.perform(as(get("/api/decisions"), et)).andExpect(status().isForbidden());
        long other = dept("");
        long shared = position(null, 10, 30);
        long mine = id(mvc.perform(as(json(post("/api/me/decisions"), body(null, "TRANSFER",
                        "\"newDepartmentId\":%d,\"newPositionId\":%d".formatted(other, shared), TODAY.plusDays(20))), et))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(get("/api/me/decisions"), et))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id==" + id + ")].oldSalary").value(12000000));
        mvc.perform(as(delete("/api/me/decisions/" + id), et)).andExpect(status().isNotFound()); // không phải người lập
        mvc.perform(as(delete("/api/me/decisions/" + mine), et)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/me/salary-history"), et)).andExpect(status().isOk());
    }

    /** Không tự duyệt quyết định về mình; nghỉ việc thì đề xuất chờ và quyết định chưa tới ngày bị hủy. */
    @Test
    void selfApprovalAndResignation() throws Exception {
        long adminId = ((Number) read(mvc.perform(as(get("/api/auth/me"), admin)).andReturn(), "$.user.id")).longValue();
        long self = id(mvc.perform(as(json(post("/api/decisions"), body(adminId, "SALARY_INCREASE", "\"newSalary\":50000000", TODAY)), admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(json(put("/api/decisions/" + self + "/approve"), "{}"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/decisions/" + self + "/reject"), "{\"note\":\"Thử\"}"), admin)).andExpect(status().isBadRequest());
        decisions.deleteById(self);

        long emp = employee("\"baseSalary\":12000000");
        long pending = propose(admin, emp, "SALARY_INCREASE", "\"newSalary\":13000000", TODAY.plusDays(3));
        mvc.perform(as(json(put("/api/users/" + emp + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Thôi việc\"}".formatted(TODAY)), admin))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/decisions/" + pending), admin))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewNote").value(DecisionService.AUTO_CANCEL_NOTE));
        mvc.perform(as(json(post("/api/decisions"), body(emp, "SALARY_INCREASE", "\"newSalary\":14000000", TODAY)), admin))
                .andExpect(status().isBadRequest());
    }
}
