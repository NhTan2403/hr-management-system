package vn.stu.mvp.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.role.RoleRepository;

class AttendanceApiTest extends ApiTestSupport {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** Thứ Hai 02/11/2026. */
    static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);

    @Autowired
    AttendanceService service;
    @Autowired
    RoleRepository roles;

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    @AfterEach
    void realClock() {
        service.useClock(null);
    }

    void at(LocalDate day, int h, int m) {
        service.useClock(Clock.fixed(day.atTime(h, m).atZone(ZONE).toInstant(), ZONE));
    }

    private long employee(String code, String fields) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"Nhân Viên %s\",\"employeeCode\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"%s}"
                .formatted(code, code, uniqueEmail(), USER_PASSWORD, fields.isEmpty() ? "" : "," + fields)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    private String tokenOf(long userId) throws Exception {
        String email = read(mvc.perform(as(get("/api/users/" + userId), admin)).andReturn(), "$.email");
        return read(login(email, USER_PASSWORD), "$.accessToken");
    }

    /** Vào ca trễ, ra ca sớm: hệ thống tính phút trễ / sớm và công, tổng hợp trên trang của tôi. */
    @Test
    void checkInAndOutComputeLateEarlyAndWorkValue() throws Exception {
        String code = unique("CC");
        String token = tokenOf(employee(code, ""));

        at(MONDAY, 7, 0);
        mvc.perform(as(post("/api/me/attendance/check-out"), token)).andExpect(status().isBadRequest());
        at(MONDAY, 8, 12);
        mvc.perform(as(post("/api/me/attendance/check-in"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkIn").value("08:12:00"))
                .andExpect(jsonPath("$.lateMinutes").value(7))
                .andExpect(jsonPath("$.workValue").value(0.0));
        mvc.perform(as(post("/api/me/attendance/check-in"), token)).andExpect(status().isConflict());
        at(MONDAY, 16, 30);
        mvc.perform(as(post("/api/me/attendance/check-out"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.earlyMinutes").value(30))
                .andExpect(jsonPath("$.workValue").value(1.0));
        // Bấm ra ca lần nữa: lấy giờ ra mới nhất
        at(MONDAY, 17, 15);
        mvc.perform(as(post("/api/me/attendance/check-out"), token))
                .andExpect(jsonPath("$.checkOut").value("17:15:00"))
                .andExpect(jsonPath("$.earlyMinutes").value(0));

        at(MONDAY.plusDays(2), 9, 0);
        mvc.perform(as(get("/api/me/attendance?month=2026-11"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.standardDays").value(21))
                .andExpect(jsonPath("$.today.workingDay").value(true))
                .andExpect(jsonPath("$.today.canCheckIn").value(true))
                .andExpect(jsonPath("$.today.shift.code").value("HC"))
                .andExpect(jsonPath("$.row.records.length()").value(1))
                .andExpect(jsonPath("$.row.totals.workDays").value(1.0))
                .andExpect(jsonPath("$.row.totals.lateCount").value(1))
                .andExpect(jsonPath("$.row.totals.lateMinutes").value(7))
                // Thứ Ba không chấm, không có đơn nghỉ: vắng
                .andExpect(jsonPath("$.row.totals.absentDays").value(1));
    }

    @Test
    void cannotCheckInOnWeekendsHolidaysOrAfterShift() throws Exception {
        String token = tokenOf(employee(unique("CC"), ""));
        at(MONDAY.minusDays(1), 9, 0);
        mvc.perform(as(post("/api/me/attendance/check-in"), token)).andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/me/attendance"), token))
                .andExpect(jsonPath("$.today.workingDay").value(false))
                .andExpect(jsonPath("$.today.canCheckIn").value(false));
        at(MONDAY, 17, 30);
        mvc.perform(as(post("/api/me/attendance/check-in"), token)).andExpect(status().isBadRequest());

        LocalDate tuesday = MONDAY.plusDays(1);
        long holiday = id(mvc.perform(as(json(post("/api/holidays"),
                "{\"holidayDate\":\"%s\",\"name\":\"Nghỉ bù thử\"}".formatted(tuesday)), admin)).andReturn());
        try {
            at(tuesday, 8, 0);
            mvc.perform(as(post("/api/me/attendance/check-in"), token)).andExpect(status().isBadRequest());
            mvc.perform(as(get("/api/me/attendance?month=2026-11"), token)).andExpect(jsonPath("$.standardDays").value(20));
        } finally {
            mvc.perform(as(delete("/api/holidays/" + holiday), admin)).andExpect(status().isNoContent());
        }
    }

    /** Phòng nhân sự xem bảng công, thêm công cho ngày quên chấm và sửa công kèm lý do. */
    @Test
    void hrFixesTimesheetWithReason() throws Exception {
        String code = unique("CC");
        long emp = employee(code, "\"startDate\":\"2026-10-01\"");
        String token = tokenOf(emp);
        at(MONDAY, 8, 40);
        long rec = id(mvc.perform(as(post("/api/me/attendance/check-in"), token)).andReturn());

        at(MONDAY.plusDays(3), 10, 0);
        mvc.perform(as(get("/api/attendances?month=2026-11&keyword=" + code), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.standardDays").value(21))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].employee.employeeCode").value(code))
                .andExpect(jsonPath("$.result[0].totals.missingCheckOut").value(1))
                .andExpect(jsonPath("$.result[0].totals.absentDays").value(2));

        // Sửa công phải có lý do; giờ ra sau giờ vào
        mvc.perform(as(json(put("/api/attendances/" + rec), "{\"checkIn\":\"08:40\",\"checkOut\":\"17:00\"}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.note").exists());
        mvc.perform(as(json(put("/api/attendances/" + rec), "{\"checkIn\":\"08:40\",\"checkOut\":\"08:00\",\"note\":\"x\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/attendances/" + rec), "{\"checkIn\":\"08:40\",\"checkOut\":\"17:00\",\"note\":\"Quên bấm ra ca\"}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lateMinutes").value(35))
                .andExpect(jsonPath("$.workValue").value(1.0))
                .andExpect(jsonPath("$.note").value("Quên bấm ra ca"));

        String tuesday = MONDAY.plusDays(1).toString();
        String body = "{\"userId\":%d,\"workDate\":\"%s\",\"checkIn\":\"08:00\",\"checkOut\":\"12:00\",\"note\":\"Đi công tác sáng\"}";
        mvc.perform(as(json(post("/api/attendances"), body.formatted(emp, tuesday)), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workValue").value(0.5));
        mvc.perform(as(json(post("/api/attendances"), body.formatted(emp, tuesday)), admin)).andExpect(status().isConflict());
        // Ngày chưa tới, cuối tuần, trước ngày vào làm: không thêm công
        mvc.perform(as(json(post("/api/attendances"), body.formatted(emp, MONDAY.plusDays(7))), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/attendances"), body.formatted(emp, MONDAY.minusDays(2))), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/attendances"), body.formatted(emp, "2026-09-30")), admin)).andExpect(status().isBadRequest());
        // Không tự sửa công của chính mình
        long adminId = ((Number) read(mvc.perform(as(get("/api/auth/me"), admin)).andReturn(), "$.user.id")).longValue();
        mvc.perform(as(json(post("/api/attendances"), body.formatted(adminId, tuesday)), admin)).andExpect(status().isBadRequest());

        mvc.perform(as(get("/api/attendances?month=2026-11&keyword=" + code), admin))
                .andExpect(jsonPath("$.result[0].totals.workDays").value(1.5))
                .andExpect(jsonPath("$.result[0].totals.payableDays").value(1.5))
                .andExpect(jsonPath("$.result[0].totals.missingCheckOut").value(0))
                .andExpect(jsonPath("$.result[0].totals.absentDays").value(1));

        byte[] xlsx = mvc.perform(as(get("/api/attendances/export?month=2026-11&keyword=" + code), admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("bang-cong-2026-11.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(xlsx, 0, 2)).isEqualTo("PK");
    }

    /** Trưởng phòng xem bảng công phòng mình, không sửa công, không xuất Excel; nhân viên không xem bảng công. */
    @Test
    void managerSeesOnlyOwnDepartment() throws Exception {
        String dcode = unique("CCD");
        long dept = id(mvc.perform(as(json(post("/api/departments"), "{\"code\":\"%s\",\"name\":\"Phòng %s\"}"
                .formatted(dcode, dcode)), admin)).andReturn());
        long managerRole = roles.findByName("MANAGER").orElseThrow().getId();
        long manager = employee(unique("CC"), "\"departmentId\":%d,\"roleIds\":[%d]".formatted(dept, managerRole));
        mvc.perform(as(json(put("/api/departments/" + dept), "{\"code\":\"%s\",\"name\":\"Phòng %s\",\"managerId\":%d}"
                .formatted(dcode, dcode, manager)), admin)).andExpect(status().isOk());
        long member = employee(unique("CC"), "\"departmentId\":%d".formatted(dept));
        long outsider = employee(unique("CC"), "");
        String managerToken = tokenOf(manager);

        mvc.perform(as(get("/api/attendances?month=2026-11&size=100"), managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(2))
                .andExpect(jsonPath("$.result[?(@.employee.id==" + member + ")]").isNotEmpty())
                .andExpect(jsonPath("$.result[?(@.employee.id==" + outsider + ")]").isEmpty());
        mvc.perform(as(get("/api/attendances/export?month=2026-11"), managerToken)).andExpect(status().isForbidden());
        mvc.perform(as(json(post("/api/attendances"), "{\"userId\":%d,\"workDate\":\"2026-11-02\",\"note\":\"x\"}"
                .formatted(member)), managerToken)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/attendances"), tokenOf(outsider))).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/shifts"), managerToken)).andExpect(status().isForbidden());
    }

    @Test
    void shiftRules() throws Exception {
        String code = unique("CA");
        String body = "{\"code\":\"%s\",\"name\":\"Ca chiều\",\"startTime\":\"%s\",\"endTime\":\"%s\",\"breakMinutes\":%d,\"lateGraceMinutes\":10}";
        mvc.perform(as(json(post("/api/shifts"), body.formatted(code, "18:00", "13:00", 0)), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/shifts"), body.formatted(code, "13:00", "14:00", 60)), admin)).andExpect(status().isBadRequest());
        long shift = id(mvc.perform(as(json(post("/api/shifts"), body.formatted(code.toLowerCase(), "13:00", "21:00", 30)), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.workMinutes").value(450))
                .andReturn());
        mvc.perform(as(json(post("/api/shifts"), body.formatted(code, "13:00", "21:00", 30)), admin)).andExpect(status().isConflict());

        // Gán ca cho nhân viên: chấm công theo ca này; ca đang dùng thì không xóa được
        long emp = employee(unique("CC"), "\"shiftId\":" + shift);
        mvc.perform(as(get("/api/users/" + emp), admin)).andExpect(jsonPath("$.shift.id").value((int) shift));
        at(MONDAY, 13, 20);
        mvc.perform(as(post("/api/me/attendance/check-in"), tokenOf(emp)))
                .andExpect(jsonPath("$.shiftCode").value(code))
                .andExpect(jsonPath("$.lateMinutes").value(10));
        mvc.perform(as(delete("/api/shifts/" + shift), admin)).andExpect(status().isBadRequest());
    }
}
