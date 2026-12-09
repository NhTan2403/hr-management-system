package vn.stu.mvp.reward;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Khen thưởng / vi phạm và nối vào kỳ lương (tháng 4/2025 — tháng riêng của bài thử này). */
class RewardApiTest extends ApiTestSupport {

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

    long employee(String code, long salary) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"NV Thưởng %s\",\"employeeCode\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"startDate\":\"2024-01-02\",\"baseSalary\":%d}"
                .formatted(code, code, uniqueEmail(), USER_PASSWORD, salary)), admin)).andExpect(status().isCreated()).andReturn());
    }

    void attendWholeMonth(long userId, YearMonth m) {
        for (LocalDate d = m.atDay(1); !d.isAfter(m.atEndOfMonth()); d = d.plusDays(1)) {
            if (WorkCalendar.isWeekend(d)) continue;
            Attendance a = new Attendance();
            a.setUser(users.getReferenceById(userId));
            a.setWorkDate(d);
            a.setCheckIn(d.atTime(8, 0).atZone(VN).toInstant());
            a.setCheckOut(d.atTime(17, 0).atZone(VN).toInstant());
            a.setWorkValue(new BigDecimal("1.00"));
            attendances.save(a);
        }
    }

    String body(long userId, String kind, long amount, String month, String date) {
        return "{\"userId\":%d,\"kind\":\"%s\",\"title\":\"%s\",\"decisionDate\":\"%s\",\"amount\":%d%s}"
                .formatted(userId, kind, kind.equals("REWARD") ? "Hoàn thành xuất sắc dự án" : "Làm hỏng thiết bị",
                        date, amount, month == null ? "" : ",\"payrollMonth\":\"" + month + "\"");
    }

    long create(long userId, String kind, long amount, String month) throws Exception {
        return id(mvc.perform(as(json(post("/api/rewards"), body(userId, kind, amount, month, "2025-04-10")), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    /** Thưởng / khấu trừ vào kỳ nháp khi tính lại; kỳ đã chốt không đổi và khóa các khoản của tháng đó. */
    @Test
    void rewardsFlowIntoDraftPayrollAndLockWithIt() throws Exception {
        String code = unique("KT");
        long emp = employee(code, 20_000_000);
        YearMonth m = YearMonth.of(2025, 4);
        attendWholeMonth(emp, m);

        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", 1_000_000, null, "2025-04-10")), admin))
                .andExpect(status().isBadRequest()); // có tiền phải chọn tháng lương
        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", 1_000_000, "2025-03", "2025-04-10")), admin))
                .andExpect(status().isBadRequest()); // tháng lương trước tháng quyết định
        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", -5, "2025-04", "2025-04-10")), admin))
                .andExpect(status().isBadRequest());
        long reward = create(emp, "REWARD", 5_000_000, "2025-04");
        long discipline = create(emp, "DISCIPLINE", 1_000_000, "2025-04");
        long noMoney = create(emp, "DISCIPLINE", 0, "2025-04");
        mvc.perform(as(get("/api/rewards/" + noMoney), admin)).andExpect(jsonPath("$.payrollMonth").doesNotExist());

        long period = id(mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":2025,\"month\":4}"), admin)).andReturn());
        // 20tr + thưởng 5tr: thuế trên 7.400.000 = 370.000; khấu trừ 1tr sau thuế → thực lĩnh 21.530.000
        mvc.perform(as(get("/api/payroll-periods/" + period + "/payslips?keyword=" + code), admin))
                .andExpect(jsonPath("$.result[0].bonus").value(5000000))
                .andExpect(jsonPath("$.result[0].penalty").value(1000000))
                .andExpect(jsonPath("$.result[0].taxableIncome").value(7400000))
                .andExpect(jsonPath("$.result[0].netSalary").value(21530000));

        // Sửa thưởng khi kỳ còn nháp → tính lại lấy số mới
        mvc.perform(as(json(put("/api/rewards/" + reward), body(emp, "REWARD", 2_000_000, "2025-04", "2025-04-10")), admin))
                .andExpect(status().isOk());
        mvc.perform(as(put("/api/payroll-periods/" + period + "/recalculate"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/payroll-periods/" + period + "/payslips?keyword=" + code), admin))
                .andExpect(jsonPath("$.result[0].bonus").value(2000000));

        // Chốt: khoản của tháng 4 bị khóa; thêm khoản mới vào tháng 4 cũng không được; tháng 5 thì được
        mvc.perform(as(put("/api/payroll-periods/" + period + "/lock"), admin)).andExpect(status().isOk());
        mvc.perform(as(get("/api/rewards/" + reward), admin)).andExpect(jsonPath("$.locked").value(true));
        mvc.perform(as(json(put("/api/rewards/" + reward), body(emp, "REWARD", 9_000_000, "2025-04", "2025-04-10")), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/rewards/" + discipline), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", 1_000_000, "2025-04", "2025-04-20")), admin))
                .andExpect(status().isBadRequest());
        create(emp, "REWARD", 1_000_000, "2025-05");
        mvc.perform(as(get("/api/payroll-periods/" + period + "/payslips?keyword=" + code), admin))
                .andExpect(jsonPath("$.result[0].bonus").value(2000000));
        // Khoản không có tiền vẫn sửa / xóa được (không thuộc kỳ lương nào)
        mvc.perform(as(delete("/api/rewards/" + noMoney), admin)).andExpect(status().isNoContent());

        mvc.perform(as(get("/api/rewards?userId=" + emp + "&payrollMonth=2025-04"), admin))
                .andExpect(jsonPath("$.meta.total").value(2));
        mvc.perform(as(get("/api/rewards/summary?userId=" + emp), admin))
                .andExpect(jsonPath("$.rewardCount").value(2))
                .andExpect(jsonPath("$.rewardAmount").value(3000000))
                .andExpect(jsonPath("$.disciplineAmount").value(1000000));
    }

    @Test
    void employeeSeesOnlyOwnAndCannotManage() throws Exception {
        String code = unique("KT");
        long emp = employee(code, 10_000_000);
        create(emp, "REWARD", 0, null);
        String email = read(mvc.perform(as(get("/api/users/" + emp), admin)).andReturn(), "$.email");
        String token = read(login(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/me/rewards"), token)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(as(get("/api/rewards"), token)).andExpect(status().isForbidden());
        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", 0, null, "2025-04-10")), token)).andExpect(status().isForbidden());
        // Ngày quyết định không sau hôm nay
        mvc.perform(as(json(post("/api/rewards"), body(emp, "REWARD", 0, null, LocalDate.now(VN).plusDays(3).toString())), admin))
                .andExpect(status().isBadRequest());
    }
}
