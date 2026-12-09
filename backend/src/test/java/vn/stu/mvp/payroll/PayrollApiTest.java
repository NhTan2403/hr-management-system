package vn.stu.mvp.payroll;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.attendance.Attendance;
import vn.stu.mvp.attendance.AttendanceRepository;
import vn.stu.mvp.attendance.WorkCalendar;
import vn.stu.mvp.user.UserRepository;

/** Tháng 3/2025: 21 ngày làm việc (test không có ngày lễ nào trong tháng này). */
class PayrollApiTest extends ApiTestSupport {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    AttendanceRepository attendances;
    @Autowired
    UserRepository users;

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long employee(String code, String fields) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"NV Lương %s\",\"employeeCode\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"startDate\":\"2024-01-02\",%s}"
                .formatted(code, code, uniqueEmail(), USER_PASSWORD, fields)), admin)).andExpect(status().isCreated()).andReturn());
    }

    /** Chấm đủ công các ngày làm việc trong tháng, trừ `skip` ngày cuối. */
    void attend(long userId, YearMonth m, int skip) {
        var days = new java.util.ArrayList<LocalDate>();
        for (LocalDate d = m.atDay(1); !d.isAfter(m.atEndOfMonth()); d = d.plusDays(1)) if (!WorkCalendar.isWeekend(d)) days.add(d);
        for (LocalDate d : days.subList(0, days.size() - skip)) {
            Attendance a = new Attendance();
            a.setUser(users.getReferenceById(userId));
            a.setWorkDate(d);
            a.setCheckIn(d.atTime(8, 0).atZone(VN).toInstant());
            a.setCheckOut(d.atTime(17, 0).atZone(VN).toInstant());
            a.setWorkValue(new BigDecimal("1.00"));
            attendances.save(a);
        }
    }

    long create(int year, int month) throws Exception {
        return id(mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":%d,\"month\":%d}".formatted(year, month)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    /** Tạo kỳ → phiếu lương theo bảng công; tính lại khi nháp; chốt rồi thì khóa; nhân viên chỉ thấy kỳ đã chốt. */
    @Test
    void periodLifecycle() throws Exception {
        String code = unique("LG");
        long emp = employee(code, "\"baseSalary\":40000000");
        long dep = employee(code + "P", "\"baseSalary\":80000000");
        mvc.perform(as(json(post("/api/users/" + dep + "/dependents"), "{\"fullName\":\"Con\",\"relationship\":\"Con\",\"taxDeduction\":true}"), admin))
                .andExpect(status().isCreated());
        long probation = employee(code + "T", "\"baseSalary\":9000000,\"employmentType\":\"PROBATION\"");
        YearMonth m = YearMonth.of(2025, 3);
        attend(emp, m, 0);
        attend(dep, m, 0);
        attend(probation, m, 0);

        long id = create(2025, 3);
        mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":2025,\"month\":3}"), admin)).andExpect(status().isConflict());
        mvc.perform(as(get("/api/payroll-periods/" + id), admin))
                .andExpect(jsonPath("$.standardDays").value(21.0))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.settings.personalDeduction").value(15500000));
        // Bậc 2: 40tr đủ công → thuế 1.530.000, thực lĩnh 34.270.000
        mvc.perform(as(get("/api/payroll-periods/" + id + "/payslips?keyword=" + code), admin))
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "')].personalIncomeTax").value(1530000))
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "')].netSalary").value(34270000))
                // Bậc 3 có người phụ thuộc, bảo hiểm theo mức trần: thuế 7.177.200
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "P')].insurance").value(4914000))
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "P')].dependentsCount").value(1))
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "P')].personalIncomeTax").value(7177200))
                // Thử việc: không bảo hiểm, bù 21,5%, khấu trừ 10%
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "T')].taxMethod").value("FLAT"))
                .andExpect(jsonPath("$.result[?(@.employee.employeeCode=='" + code + "T')].netSalary").value(9841500));

        // Nghỉ việc giữa tháng vẫn có phiếu theo công đã làm; tính lại
        long leaver = employee(code + "N", "\"baseSalary\":21000000");
        attend(leaver, m, 14);
        mvc.perform(as(json(put("/api/users/" + leaver + "/status"), "{\"status\":\"RESIGNED\",\"date\":\"2025-03-11\",\"reason\":\"Thôi việc\"}"), admin))
                .andExpect(status().isOk());
        mvc.perform(as(put("/api/payroll-periods/" + id + "/recalculate"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/payroll-periods/" + id + "/payslips?keyword=" + code + "N"), admin))
                .andExpect(jsonPath("$.result[0].actualDays").value(7.0))
                .andExpect(jsonPath("$.result[0].earnedSalary").value(7000000))
                .andExpect(jsonPath("$.result[0].insurance").value(0)); // 14 ngày không hưởng lương: không đóng bảo hiểm

        String empToken = read(login(read(mvc.perform(as(get("/api/users/" + emp), admin)).andReturn(), "$.email"), USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/me/payslips"), empToken)).andExpect(jsonPath("$.length()").value(0)); // chưa chốt
        mvc.perform(as(get("/api/payroll-periods"), empToken)).andExpect(status().isForbidden());

        mvc.perform(as(put("/api/payroll-periods/" + id + "/lock"), admin))
                .andExpect(jsonPath("$.status").value("LOCKED"))
                .andExpect(jsonPath("$.lockedBy.name").exists());
        mvc.perform(as(put("/api/payroll-periods/" + id + "/recalculate"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/payroll-periods/" + id), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/me/payslips"), empToken))
                .andExpect(jsonPath("$[0].year").value(2025))
                .andExpect(jsonPath("$[0].netSalary").value(34270000));
        mvc.perform(as(get("/api/payroll-periods/" + id + "/export"), admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("bang-luong-2025-03.xlsx")));
    }

    @Test
    void rulesForCreatingAndLocking() throws Exception {
        LocalDate today = LocalDate.now(VN);
        YearMonth next = YearMonth.from(today).plusMonths(1);
        mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":%d,\"month\":%d}".formatted(next.getYear(), next.getMonthValue())), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":2025,\"month\":13}"), admin))
                .andExpect(status().isBadRequest());
        // Tháng hiện tại chưa kết thúc: tạo được (xem trước) nhưng chưa chốt được; xóa được khi còn nháp
        YearMonth now = YearMonth.from(today);
        long id = create(now.getYear(), now.getMonthValue());
        mvc.perform(as(put("/api/payroll-periods/" + id + "/lock"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/payroll-periods/" + id), admin)).andExpect(status().isNoContent());
    }
}
