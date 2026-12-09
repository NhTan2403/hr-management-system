package vn.stu.mvp.payroll;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Thông số tính lương hiện hành lấy từ cấu hình app.payroll.* (kiểm tra ngay khi khởi động). */
@Component
public class PayrollSettings {

    private final long personalDeduction;
    private final long dependentDeduction;
    private final BigDecimal insuranceRate;
    private final TaxTable taxTable;
    private final BigDecimal employerInsuranceRate;
    private final long insuranceSalaryCap;
    private final BigDecimal flatTaxRate;
    private final long flatTaxThreshold;

    public PayrollSettings(@Value("${app.payroll.personal-deduction}") long personalDeduction,
                           @Value("${app.payroll.dependent-deduction}") long dependentDeduction,
                           @Value("${app.payroll.insurance-rate}") BigDecimal insuranceRate,
                           @Value("${app.payroll.tax-brackets}") String taxBrackets,
                           @Value("${app.payroll.employer-insurance-rate}") BigDecimal employerInsuranceRate,
                           @Value("${app.payroll.insurance-salary-cap}") long insuranceSalaryCap,
                           @Value("${app.payroll.flat-tax-rate}") BigDecimal flatTaxRate,
                           @Value("${app.payroll.flat-tax-threshold}") long flatTaxThreshold) {
        if (employerInsuranceRate.signum() < 0 || employerInsuranceRate.compareTo(BigDecimal.ONE) >= 0
                || flatTaxRate.signum() < 0 || flatTaxRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Tỷ lệ bảo hiểm / thuế suất khấu trừ phải từ 0 đến dưới 1");
        }
        if (insuranceSalaryCap <= 0 || flatTaxThreshold < 0) throw new IllegalArgumentException("Mức trần, ngưỡng không hợp lệ");
        this.employerInsuranceRate = employerInsuranceRate;
        this.insuranceSalaryCap = insuranceSalaryCap;
        this.flatTaxRate = flatTaxRate;
        this.flatTaxThreshold = flatTaxThreshold;
        if (personalDeduction < 0 || dependentDeduction < 0) throw new IllegalArgumentException("Mức giảm trừ không được âm");
        if (insuranceRate.signum() < 0 || insuranceRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Tỷ lệ bảo hiểm phải từ 0 đến dưới 1");
        }
        this.personalDeduction = personalDeduction;
        this.dependentDeduction = dependentDeduction;
        this.insuranceRate = insuranceRate;
        this.taxTable = TaxTable.parse(taxBrackets);
    }

    public long personalDeduction() { return personalDeduction; }
    public long dependentDeduction() { return dependentDeduction; }
    public BigDecimal insuranceRate() { return insuranceRate; }
    public TaxTable taxTable() { return taxTable; }
    public BigDecimal employerInsuranceRate() { return employerInsuranceRate; }
    public long insuranceSalaryCap() { return insuranceSalaryCap; }
    public BigDecimal flatTaxRate() { return flatTaxRate; }
    public long flatTaxThreshold() { return flatTaxThreshold; }
}
