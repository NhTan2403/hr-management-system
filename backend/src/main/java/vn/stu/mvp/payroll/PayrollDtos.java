package vn.stu.mvp.payroll;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

public final class PayrollDtos {

    private PayrollDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "Vui lòng chọn năm") @Min(value = 2000, message = "Năm không hợp lệ") @Max(value = 2100, message = "Năm không hợp lệ") Integer year,
            @NotNull(message = "Vui lòng chọn tháng") @Min(value = 1, message = "Tháng từ 1 đến 12") @Max(value = 12, message = "Tháng từ 1 đến 12") Integer month) {
    }

    /** Thông số đã dùng khi tính kỳ lương. */
    public record Settings(long personalDeduction, long dependentDeduction, BigDecimal insuranceRate,
                           BigDecimal employerInsuranceRate, long insuranceSalaryCap, String taxBrackets,
                           BigDecimal flatTaxRate, long flatTaxThreshold) {

        static Settings of(PayrollPeriod p) {
            return new Settings(p.getPersonalDeduction(), p.getDependentDeduction(), p.getInsuranceRate(),
                    p.getEmployerInsuranceRate(), p.getInsuranceSalaryCap(), p.getTaxBrackets(), p.getFlatTaxRate(),
                    p.getFlatTaxThreshold());
        }
    }

    /** Kỳ lương kèm tổng: số người, tổng thu nhập (gồm thưởng / phạt), bảo hiểm, thuế, thực lĩnh. */
    public record PeriodResponse(Long id, int year, int month, BigDecimal standardDays, PayrollStatus status,
                                 Ref lockedBy, Instant lockedAt, Instant calculatedAt, long headcount, long totalIncome,
                                 long totalInsurance, long totalTax, long totalNet, Settings settings, Instant createdAt) {

        static PeriodResponse from(PayrollPeriod p, Object[] totals) {
            return new PeriodResponse(p.getId(), p.getYear(), p.getMonth(), p.getStandardDays(), p.getStatus(),
                    p.getLockedBy() == null ? null : new Ref(p.getLockedBy().getId(), p.getLockedBy().getName()),
                    p.getLockedAt(), p.getCalculatedAt(), num(totals[0]), num(totals[1]), num(totals[2]), num(totals[3]),
                    num(totals[4]), Settings.of(p), p.getCreatedAt());
        }

        private static long num(Object o) {
            return o == null ? 0 : ((Number) o).longValue();
        }
    }

    public record Employee(Long id, String employeeCode, String name, String avatar, String department, String position) {

        static Employee of(User u) {
            return new Employee(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                    u.getDepartment() == null ? null : u.getDepartment().getName(),
                    u.getPosition() == null ? null : u.getPosition().getName());
        }
    }

    public record PayslipResponse(Long id, Long periodId, int year, int month, PayrollStatus periodStatus, Employee employee,
                                  long baseSalary, long allowance, BigDecimal standardDays, BigDecimal actualDays,
                                  long earnedSalary, long insuranceAllowance, long grossSalary, long bonus, long penalty,
                                  long insurance, int dependentsCount, long familyDeduction, TaxMethod taxMethod,
                                  long taxableIncome, long personalIncomeTax, long netSalary) {

        static PayslipResponse from(Payslip s) {
            PayrollPeriod p = s.getPeriod();
            long earned = s.getGrossSalary() - s.getAllowance() - s.getInsuranceAllowance();
            long deduction = s.getTaxMethod() == TaxMethod.PROGRESSIVE
                    ? p.getPersonalDeduction() + (long) s.getDependentsCount() * p.getDependentDeduction() : 0;
            return new PayslipResponse(s.getId(), p.getId(), p.getYear(), p.getMonth(), p.getStatus(), Employee.of(s.getUser()),
                    s.getBaseSalary(), s.getAllowance(), s.getStandardDays(), s.getActualDays(), earned,
                    s.getInsuranceAllowance(), s.getGrossSalary(), s.getBonus(), s.getPenalty(), s.getInsurance(),
                    s.getDependentsCount(), deduction, s.getTaxMethod(), s.getTaxableIncome(), s.getPersonalIncomeTax(), s.getNetSalary());
        }
    }
}
