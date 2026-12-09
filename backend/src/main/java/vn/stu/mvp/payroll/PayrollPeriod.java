package vn.stu.mvp.payroll;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import vn.stu.mvp.common.AuditedEntity;
import vn.stu.mvp.user.User;

/** Kỳ lương một tháng, kèm thông số đã dùng khi tính (giảm trừ, bảo hiểm, biểu thuế). */
@Entity
@Table(name = "payroll_periods")
public class PayrollPeriod extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int year;

    @Column(nullable = false)
    private int month;

    @Column(name = "standard_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal standardDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PayrollStatus status = PayrollStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locked_by")
    private User lockedBy;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "calculated_at")
    private Instant calculatedAt;

    @Column(name = "personal_deduction", nullable = false)
    private long personalDeduction;

    @Column(name = "dependent_deduction", nullable = false)
    private long dependentDeduction;

    @Column(name = "insurance_rate", nullable = false, precision = 6, scale = 4)
    private BigDecimal insuranceRate;

    @Column(name = "employer_insurance_rate", nullable = false, precision = 6, scale = 4)
    private BigDecimal employerInsuranceRate;

    @Column(name = "insurance_salary_cap", nullable = false)
    private long insuranceSalaryCap;

    @Column(name = "tax_brackets", nullable = false)
    private String taxBrackets;

    @Column(name = "flat_tax_rate", nullable = false, precision = 6, scale = 4)
    private BigDecimal flatTaxRate;

    @Column(name = "flat_tax_threshold", nullable = false)
    private long flatTaxThreshold;

    /** Chép thông số hiện hành vào kỳ (lúc tạo và mỗi lần tính lại khi còn nháp). */
    public void useSettings(PayrollSettings s) {
        personalDeduction = s.personalDeduction();
        dependentDeduction = s.dependentDeduction();
        insuranceRate = s.insuranceRate();
        employerInsuranceRate = s.employerInsuranceRate();
        insuranceSalaryCap = s.insuranceSalaryCap();
        taxBrackets = s.taxTable().text();
        flatTaxRate = s.flatTaxRate();
        flatTaxThreshold = s.flatTaxThreshold();
    }

    public YearMonth yearMonth() {
        return YearMonth.of(year, month);
    }

    public Long getId() { return id; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public int getMonth() { return month; }
    public void setMonth(int month) { this.month = month; }
    public BigDecimal getStandardDays() { return standardDays; }
    public void setStandardDays(BigDecimal standardDays) { this.standardDays = standardDays; }
    public PayrollStatus getStatus() { return status; }
    public void setStatus(PayrollStatus status) { this.status = status; }
    public User getLockedBy() { return lockedBy; }
    public void setLockedBy(User lockedBy) { this.lockedBy = lockedBy; }
    public Instant getLockedAt() { return lockedAt; }
    public void setLockedAt(Instant lockedAt) { this.lockedAt = lockedAt; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }
    public long getPersonalDeduction() { return personalDeduction; }
    public void setPersonalDeduction(long personalDeduction) { this.personalDeduction = personalDeduction; }
    public long getDependentDeduction() { return dependentDeduction; }
    public void setDependentDeduction(long dependentDeduction) { this.dependentDeduction = dependentDeduction; }
    public BigDecimal getInsuranceRate() { return insuranceRate; }
    public void setInsuranceRate(BigDecimal insuranceRate) { this.insuranceRate = insuranceRate; }
    public String getTaxBrackets() { return taxBrackets; }
    public BigDecimal getEmployerInsuranceRate() { return employerInsuranceRate; }
    public long getInsuranceSalaryCap() { return insuranceSalaryCap; }
    public BigDecimal getFlatTaxRate() { return flatTaxRate; }
    public long getFlatTaxThreshold() { return flatTaxThreshold; }
    public void setTaxBrackets(String taxBrackets) { this.taxBrackets = taxBrackets; }
}
