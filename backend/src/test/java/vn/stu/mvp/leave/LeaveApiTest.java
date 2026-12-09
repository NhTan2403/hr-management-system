package vn.stu.mvp.leave;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.role.RoleRepository;

class LeaveApiTest extends ApiTestSupport {

    @Autowired
    RoleRepository roles;

    String admin;
    String user;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
        user = newUserToken();
    }

    /** Thứ Hai của tuần thứ `weeks` tính từ tuần sau (luôn ở tương lai, không dính cuối tuần). */
    static LocalDate monday(int weeks) {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(weeks);
    }

    private static String body(String type, LocalDate start, LocalDate end) {
        return "{\"type\":\"%s\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Về quê\"}".formatted(type, start, end);
    }

    private long submit(String token, LocalDate start, LocalDate end) throws Exception {
        return submit(token, "ANNUAL", start, end);
    }

    private long submit(String token, String type, LocalDate start, LocalDate end) throws Exception {
        return id(mvc.perform(as(json(post("/api/me/leaves"), body(type, start, end)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn());
    }

    private long employee(String fields) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"Nhân Viên Thử\",\"email\":\"%s\",\"password\":\"%s\"%s}"
                .formatted(uniqueEmail(), USER_PASSWORD, fields.isEmpty() ? "" : "," + fields)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    private String tokenOf(long userId) throws Exception {
        String email = read(mvc.perform(as(get("/api/users/" + userId), admin)).andReturn(), "$.email");
        return read(login(email, USER_PASSWORD), "$.accessToken");
    }

    private long balanceId(String token, int year) throws Exception {
        return ((Number) read(mvc.perform(as(get("/api/me/leave-balance?year=" + year), token)).andReturn(), "$.id")).longValue();
    }

    /** Luồng chính: gửi đơn → người duyệt duyệt → trừ quỹ phép, nhân viên thấy kết quả. */
    @Test
    void submitApproveAndDeductBalance() throws Exception {
        LocalDate start = monday(0);
        // Thứ Sáu → thứ Hai: 4 ngày theo lịch nhưng chỉ 2 ngày làm việc
        long id = submit(user, start.plusDays(4), start.plusDays(7));

        mvc.perform(as(get("/api/me/leaves"), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].days").value(4))
                .andExpect(jsonPath("$.result[0].workingDays").value(2.0));
        mvc.perform(as(get("/api/me/leave-balance"), user))
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.entitledDays").value(12.0))
                .andExpect(jsonPath("$.pendingDays").value(2.0))
                .andExpect(jsonPath("$.availableDays").value(10.0));

        mvc.perform(as(get("/api/leaves?status=PENDING"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[?(@.id==" + id + ")]").isNotEmpty());

        mvc.perform(as(json(put("/api/leaves/" + id + "/approve"), "{\"note\":\"Đồng ý\"}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewNote").value("Đồng ý"))
                .andExpect(jsonPath("$.reviewedBy.email").value(ADMIN_EMAIL));

        mvc.perform(as(get("/api/me/leave-balance"), user))
                .andExpect(jsonPath("$.usedDays").value(2.0))
                .andExpect(jsonPath("$.pendingDays").value(0.0))
                .andExpect(jsonPath("$.remainingDays").value(10.0));

        // Đã xử lý thì không duyệt lại, không rút được nữa
        mvc.perform(as(json(put("/api/leaves/" + id + "/reject"), "{\"note\":\"x\"}"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/me/leaves/" + id), user)).andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/me/leaves/summary"), user))
                .andExpect(jsonPath("$.approved").value(1))
                .andExpect(jsonPath("$.pending").value(0));
    }

    @Test
    void validatesDates() throws Exception {
        LocalDate start = monday(1);
        mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", start, start.minusDays(1))), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", LocalDate.now().minusDays(1), start)), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), body("UNPAID", start, start.plusDays(40))), user))
                .andExpect(status().isBadRequest());
        // Chỉ thứ Bảy, Chủ nhật: không có ngày làm việc nào để xin nghỉ
        mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", start.minusDays(2), start.minusDays(1))), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), "{\"type\":\"ANNUAL\",\"reason\":\"\"}"), user))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.startDate").exists())
                .andExpect(jsonPath("$.errors.reason").exists());

        submit(user, start, start.plusDays(2));
        // Trùng khoảng ngày với đơn đang chờ
        mvc.perform(as(json(post("/api/me/leaves"), body("SICK", start.plusDays(1), start.plusDays(4))), user))
                .andExpect(status().isConflict());
    }

    /** Đơn phép năm không vượt số ngày còn lại (trừ cả đơn đang chờ); nghỉ ốm / không lương không trừ quỹ. */
    @Test
    void annualLeaveCannotExceedBalance() throws Exception {
        // Dùng tháng 3 năm sau để mọi đơn trong bài thử cùng một năm (quỹ phép tính theo năm)
        LocalDate start = LocalDate.of(LocalDate.now().getYear() + 1, 3, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        String y = "?year=" + start.getYear();
        long balance = balanceId(user, start.getYear());
        mvc.perform(as(json(put("/api/leave-balances/" + balance), "{\"entitledDays\":3.5}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitledDays").value(3.5))
                .andExpect(jsonPath("$.defaultDays").value(12.0));
        mvc.perform(as(json(put("/api/leave-balances/" + balance), "{\"entitledDays\":3.3}"), admin))
                .andExpect(status().isBadRequest());

        long first = submit(user, start, start.plusDays(1));
        // Còn 3,5 − 2 đang chờ = 1,5 ngày: đơn 2 ngày bị từ chối ngay khi gửi
        mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", start.plusDays(7), start.plusDays(8))), user))
                .andExpect(status().isBadRequest());
        submit(user, "SICK", start.plusDays(7), start.plusDays(11));
        submit(user, "UNPAID", start.plusDays(14), start.plusDays(15));

        mvc.perform(as(json(put("/api/leaves/" + first + "/approve"), "{}"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/me/leave-balance" + y), user))
                .andExpect(jsonPath("$.usedDays").value(2.0))
                .andExpect(jsonPath("$.remainingDays").value(1.5));
        // Không hạ số ngày được cấp xuống dưới số đã dùng
        mvc.perform(as(json(put("/api/leave-balances/" + balance), "{\"entitledDays\":1}"), admin))
                .andExpect(status().isBadRequest());

        mvc.perform(as(get("/api/leave-balances" + y + "&keyword=Người Dùng Thử"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[?(@.id==" + balance + ")].usedDays").value(2.0));
        mvc.perform(as(get("/api/leave-balances"), user)).andExpect(status().isForbidden());
        // Không tự sửa quỹ phép của chính mình
        long own = balanceId(admin, start.getYear());
        mvc.perform(as(json(put("/api/leave-balances/" + own), "{\"entitledDays\":20}"), admin)).andExpect(status().isBadRequest());
    }

    @Test
    void holidaysAreNotCounted() throws Exception {
        LocalDate start = monday(30);
        long holiday = id(mvc.perform(as(json(post("/api/holidays"),
                        "{\"holidayDate\":\"%s\",\"name\":\"Ngày lễ thử\"}".formatted(start.plusDays(2))), admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(json(post("/api/holidays"),
                        "{\"holidayDate\":\"%s\",\"name\":\"Trùng ngày\"}".formatted(start.plusDays(2))), admin))
                .andExpect(status().isConflict());
        try {
            mvc.perform(as(get("/api/me/leaves/preview?startDate=%s&endDate=%s".formatted(start, start.plusDays(4))), user))
                    .andExpect(jsonPath("$.workingDays").value(4))
                    .andExpect(jsonPath("$.holidays['" + start.plusDays(2) + "']").value("Ngày lễ thử"));
            long id = submit(user, start, start.plusDays(4));
            mvc.perform(as(get("/api/leaves/" + id), admin)).andExpect(jsonPath("$.workingDays").value(4.0));
            mvc.perform(as(delete("/api/me/leaves/" + id), user)).andExpect(status().isNoContent());
            // Chỉ ngày lễ: không cần xin nghỉ
            mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", start.plusDays(2), start.plusDays(2))), user))
                    .andExpect(status().isBadRequest());
        } finally {
            mvc.perform(as(delete("/api/holidays/" + holiday), admin)).andExpect(status().isNoContent());
        }
    }

    /** Trưởng phòng chỉ thấy và duyệt đơn của nhân viên phòng mình; từ chối phải có lý do. */
    @Test
    void managerReviewsOnlyOwnDepartment() throws Exception {
        String code = unique("NP");
        long dept = id(mvc.perform(as(json(post("/api/departments"), "{\"code\":\"%s\",\"name\":\"Phòng %s\"}"
                .formatted(code, code)), admin)).andReturn());
        long managerRole = roles.findByName("MANAGER").orElseThrow().getId();
        long manager = employee("\"departmentId\":%d,\"roleIds\":[%d]".formatted(dept, managerRole));
        mvc.perform(as(json(put("/api/departments/" + dept), "{\"code\":\"%s\",\"name\":\"Phòng %s\",\"managerId\":%d}"
                .formatted(code, code, manager)), admin)).andExpect(status().isOk());
        long member = employee("\"departmentId\":%d".formatted(dept));
        String managerToken = tokenOf(manager);
        String memberToken = tokenOf(member);

        LocalDate start = monday(3);
        long mine = submit(memberToken, start, start);
        long outsider = submit(user, start, start);
        long own = submit(managerToken, start.plusDays(1), start.plusDays(1));

        mvc.perform(as(get("/api/leaves"), managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].id").value((int) mine))
                .andExpect(jsonPath("$.result[0].user.department.id").value((int) dept));
        mvc.perform(as(get("/api/leaves/" + outsider), managerToken)).andExpect(status().isForbidden());
        mvc.perform(as(json(put("/api/leaves/" + outsider + "/approve"), "{}"), managerToken)).andExpect(status().isForbidden());
        mvc.perform(as(json(put("/api/leaves/" + own + "/approve"), "{}"), managerToken)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/leaves/" + mine + "/reject"), "{}"), managerToken)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/leaves/" + mine + "/approve"), "{}"), managerToken)).andExpect(status().isOk());

        mvc.perform(as(get("/api/leaves/calendar?month=" + start.toString().substring(0, 7)), managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + mine + ")]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.id==" + outsider + ")]").isEmpty());
        // Đồng nghiệp cùng phòng thấy đơn đã duyệt trên lịch nghỉ, không thấy lý do
        mvc.perform(as(get("/api/me/leaves/team?month=" + start.toString().substring(0, 7)), managerToken))
                .andExpect(jsonPath("$[?(@.id==" + mine + ")]").isNotEmpty())
                .andExpect(jsonPath("$[0].reason").doesNotExist());
        // Trưởng phòng không quản lý quỹ phép
        mvc.perform(as(get("/api/leave-balances"), managerToken)).andExpect(status().isForbidden());
    }

    @Test
    void internsHaveNoAnnualLeaveAndResignationRejectsPending() throws Exception {
        long intern = employee("\"employmentType\":\"INTERN\",\"startDate\":\"2026-01-05\"");
        String token = tokenOf(intern);
        mvc.perform(as(get("/api/me/leave-balance"), token)).andExpect(jsonPath("$.eligible").value(false));
        LocalDate start = monday(4);
        mvc.perform(as(json(post("/api/me/leaves"), body("ANNUAL", start, start)), token)).andExpect(status().isBadRequest());
        long unpaid = submit(token, "UNPAID", start, start);

        mvc.perform(as(json(put("/api/users/" + intern + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Hết thực tập\"}".formatted(LocalDate.now())), admin))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/leaves/" + unpaid), admin))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewNote").value("Tự động từ chối do nhân viên nghỉ việc"));
    }

    @Test
    void usersOnlyTouchTheirOwnRequestsAndCannotReview() throws Exception {
        LocalDate start = monday(5);
        long id = submit(user, start, start);
        String other = newUserToken();

        mvc.perform(as(delete("/api/me/leaves/" + id), other)).andExpect(status().isNotFound());
        mvc.perform(as(get("/api/me/leaves"), other)).andExpect(jsonPath("$.meta.total").value(0));
        // Vai trò USER mặc định không có quyền xem/duyệt đơn của người khác
        mvc.perform(as(get("/api/leaves"), user)).andExpect(status().isForbidden());
        mvc.perform(as(put("/api/leaves/" + id + "/approve"), user)).andExpect(status().isForbidden());

        mvc.perform(as(delete("/api/me/leaves/" + id), user)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/leaves/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void reviewerCannotApproveOwnRequest() throws Exception {
        LocalDate start = monday(6);
        long id = submit(admin, "UNPAID", start, start);
        mvc.perform(as(put("/api/leaves/" + id + "/approve"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/me/leaves/" + id), admin)).andExpect(status().isNoContent());
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/me/leaves")).andExpect(status().isUnauthorized());
    }
}
