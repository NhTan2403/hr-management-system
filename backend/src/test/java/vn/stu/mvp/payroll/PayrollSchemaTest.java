package vn.stu.mvp.payroll;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.user.UserRepository;

/** Bảng payroll_periods, payslips (V9) khớp entity; khóa duy nhất; cấu hình thuế đọc được; người có phiếu lương không xóa được. */
class PayrollSchemaTest extends ApiTestSupport {

    @Autowired
    PayrollPeriodRepository periods;
    @Autowired
    PayslipRepository payslips;
    @Autowired
    UserRepository users;
    @Autowired
    PayrollSettings settings;

    private PayrollPeriod period(int year, int month) {
        PayrollPeriod p = new PayrollPeriod();
        p.setYear(year);
        p.setMonth(month);
        p.setStandardDays(new BigDecimal("21.0"));
        p.useSettings(settings);
        return periods.saveAndFlush(p);
    }

    @Test
    void settingsComeFromConfiguration() {
        assertThat(settings.personalDeduction()).isEqualTo(15_500_000);
        assertThat(settings.dependentDeduction()).isEqualTo(6_200_000);
        assertThat(settings.insuranceRate()).isEqualByComparingTo("0.105");
        assertThat(settings.taxTable().brackets()).hasSize(5);
        assertThat(settings.employerInsuranceRate()).isEqualByComparingTo("0.215");
        assertThat(settings.insuranceSalaryCap()).isEqualTo(46_800_000);
        assertThat(settings.flatTaxRate()).isEqualByComparingTo("0.10");
        assertThat(settings.flatTaxThreshold()).isEqualTo(5_000_000);
    }

    @Test
    void periodsAndPayslipsAreUniqueAndGuardUserDeletion() throws Exception {
        PayrollPeriod p = period(2031, 1);
        assertThatThrownBy(() -> period(2031, 1)).isInstanceOf(DataIntegrityViolationException.class);
        long userId = id(createUser(uniqueEmail()));
        Payslip s = new Payslip();
        s.setPeriod(p);
        s.setUser(users.getReferenceById(userId));
        s.setStandardDays(new BigDecimal("21.0"));
        s.setActualDays(new BigDecimal("20.5"));
        s.setBaseSalary(10_000_000);
        s.setNetSalary(9_000_000);
        payslips.saveAndFlush(s);
        assertThat(payslips.findByPeriodId(p.getId())).hasSize(1);

        // Đã có phiếu lương: không xóa tài khoản được (cho nghỉ việc thay vì xóa)
        mvc.perform(as(delete("/api/users/" + userId), adminToken())).andExpect(status().isBadRequest());
        payslips.deleteAll(payslips.findByPeriodId(p.getId()));
        periods.delete(p);
        mvc.perform(as(delete("/api/users/" + userId), adminToken())).andExpect(status().isNoContent());
    }
}
