package vn.stu.mvp.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.attendance.Attendance;
import vn.stu.mvp.attendance.AttendanceRepository;
import vn.stu.mvp.contract.Contract;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractStatus;
import vn.stu.mvp.contract.ContractType;
import vn.stu.mvp.user.UserRepository;

class ReportApiTest extends ApiTestSupport {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    UserRepository users;
    @Autowired
    AttendanceRepository attendances;
    @Autowired
    ContractRepository contracts;

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long dept(String name) throws Exception {
        return id(mvc.perform(as(json(post("/api/departments"), "{\"code\":\"%s\",\"name\":\"%s\"}".formatted(unique("BC"), name)), admin)).andReturn());
    }

    long employee(String fields) throws Exception {
        String code = unique("BCN");
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"NV Báo cáo\",\"employeeCode\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",%s}"
                .formatted(code, uniqueEmail(), USER_PASSWORD, fields)), admin)).andExpect(status().isCreated()).andReturn());
    }

    void attend(long userId, LocalDate day, int late) {
        Attendance a = new Attendance();
        a.setUser(users.getReferenceById(userId));
        a.setWorkDate(day);
        a.setCheckIn(day.atTime(8, late).atZone(VN).toInstant());
        a.setCheckOut(day.atTime(17, 0).atZone(VN).toInstant());
        a.setLateMinutes(late);
        a.setWorkValue(new BigDecimal("1.00"));
        attendances.save(a);
    }

    @Test
    void headcountTurnoverAndExpiringContracts() throws Exception {
        String name = "Phòng báo cáo " + unique("");
        long d = dept(name);
        long emp = employee("\"departmentId\":%d,\"startDate\":\"2023-02-10\",\"gender\":\"FEMALE\",\"dateOfBirth\":\"1996-05-01\",\"employmentType\":\"FULL_TIME\"".formatted(d));
        mvc.perform(as(get("/api/reports/headcount"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.byDepartment[?(@.label=='" + name + "')].count").value(1))
                .andExpect(jsonPath("$.byAge.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));
        mvc.perform(as(get("/api/reports/turnover?year=2023"), admin))
                .andExpect(jsonPath("$.months.length()").value(12))
                .andExpect(jsonPath("$.months[1].hires").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        Contract c = new Contract();
        c.setContractNo(unique("HDBC"));
        c.setUser(users.getReferenceById(emp));
        c.setType(ContractType.FIXED_TERM);
        LocalDate today = LocalDate.now(VN);
        c.setStartDate(today.minusMonths(11));
        c.setEndDate(today.plusDays(20));
        c.setSalary(15_000_000L);
        c.setStatus(ContractStatus.ACTIVE);
        contracts.save(c);
        mvc.perform(as(get("/api/reports/contracts-expiring?days=30"), admin))
                .andExpect(jsonPath("$[?(@.contractNo=='" + c.getContractNo() + "')].daysLeft").value(20))
                .andExpect(jsonPath("$[?(@.contractNo=='" + c.getContractNo() + "')].hasDraftRenewal").value(false));
        mvc.perform(as(get("/api/reports/contracts-expiring?days=10"), admin))
                .andExpect(jsonPath("$[?(@.contractNo=='" + c.getContractNo() + "')]").isEmpty());
        mvc.perform(as(get("/api/reports/contracts-expiring?days=0"), admin)).andExpect(status().isBadRequest());
    }

    /** Tháng 5/2024: 4 ngày chấm công, 1 lần trễ 20 phút → 25%. */
    @Test
    void latenessByDepartment() throws Exception {
        String name = "Phòng trễ " + unique("");
        long d = dept(name);
        long emp = employee("\"departmentId\":%d".formatted(d));
        attend(emp, LocalDate.of(2024, 5, 6), 0);
        attend(emp, LocalDate.of(2024, 5, 7), 20);
        attend(emp, LocalDate.of(2024, 5, 8), 0);
        attend(emp, LocalDate.of(2024, 5, 9), 0);
        mvc.perform(as(get("/api/reports/lateness?month=2024-05"), admin))
                .andExpect(jsonPath("$.byDepartment[?(@.department=='" + name + "')].rate").value(25.0))
                .andExpect(jsonPath("$.byDepartment[?(@.department=='" + name + "')].lateMinutes").value(20))
                .andExpect(jsonPath("$.top[?(@.employeeId==" + emp + ")].lateCount").value(1));
    }

    /** Chi phí = tổng thu nhập + bảo hiểm phần công ty (bảo hiểm người lao động × 21,5 / 10,5). */
    @Test
    void payrollCostByDepartment() throws Exception {
        String name = "Phòng chi phí " + unique("");
        long d = dept(name);
        long emp = employee("\"departmentId\":%d,\"startDate\":\"2024-01-02\",\"baseSalary\":21000000".formatted(d));
        for (LocalDate day = LocalDate.of(2024, 2, 1); day.getMonthValue() == 2; day = day.plusDays(1)) {
            if (day.getDayOfWeek().getValue() <= 5) attend(emp, day, 0);
        }
        mvc.perform(as(json(post("/api/payroll-periods"), "{\"year\":2024,\"month\":2}"), admin)).andExpect(status().isCreated());
        // 21tr đủ công: bảo hiểm người lao động 2.205.000; công ty 21tr × 21,5% = 4.515.000; chi phí 25.515.000
        mvc.perform(as(get("/api/reports/payroll-cost?year=2024&groupBy=department"), admin))
                .andExpect(jsonPath("$.months[0].month").value(2))
                .andExpect(jsonPath("$.months[0].byGroup['" + name + "']").value(25515000))
                .andExpect(jsonPath("$.groups").isArray());
        mvc.perform(as(get("/api/reports/payroll-cost?groupBy=abc"), admin)).andExpect(status().isBadRequest());
    }

    @Test
    void exportsAndPermissions() throws Exception {
        for (String name : new String[] {"payroll-cost", "headcount", "turnover", "contracts-expiring", "lateness"}) {
            byte[] xlsx = mvc.perform(as(get("/api/reports/" + name + "/export"), admin)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsByteArray();
            assertThat(new String(xlsx, 0, 2)).isEqualTo("PK");
        }
        mvc.perform(as(get("/api/reports/khong-co/export"), admin)).andExpect(status().isBadRequest());
        String user = newUserToken();
        mvc.perform(as(get("/api/reports/headcount"), user)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/reports/headcount/export"), user)).andExpect(status().isForbidden());
    }
}
