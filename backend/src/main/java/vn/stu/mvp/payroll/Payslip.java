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
import vn.stu.mvp.common.AuditedEntity;
import vn.stu.mvp.user.User;

/** Phiếu lương một người trong một kỳ (mỗi người mỗi kỳ một phiếu). Tiền tính bằng đồng. */
@Entity
@Table(name = "payslips")
public class Payslip extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private PayrollPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "base_salary", nullable = false)
    private long baseSalary;

    @Column(nullable = false)
    private long allowance;

    @Column(name = "standard_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal standardDays;

    @Column(name = "actual_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal actualDays;

    @Column(name = "insurance_allowance", nullable = false)
    private long insuranceAllowance;

    @Enumerated(EnumType.STRING)
    @Column(name = "tax_method", nullable = false)
    private TaxMethod taxMethod = TaxMethod.PROGRESSIVE;

    @Column(name = "gross_salary", nullable = false)
    private long grossSalary;

    @Column(nullable = false)
    private long bonus;

    @Column(nullable = false)
    private long penalty;

    @Column(nullable = false)
    private long insurance;

    @Column(name = "dependents_count", nullable = false)
    private int dependentsCount;

    @Column(name = "taxable_income", nullable = false)
    private long taxableIncome;

    @Column(name = "personal_income_tax", nullable = false)
    private long personalIncomeTax;

    @Column(name = "net_salary", nullable = false)
    private long netSalary;

    public Long getId() { return id; }
    public PayrollPeriod getPeriod() { return period; }
    public void setPeriod(PayrollPeriod period) { this.period = period; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public long getBaseSalary() { return baseSalary; }
    public void setBaseSalary(long baseSalary) { this.baseSalary = baseSalary; }
    public long getAllowance() { return allowance; }
    public void setAllowance(long allowance) { this.allowance = allowance; }
    public BigDecimal getStandardDays() { return standardDays; }
    public void setStandardDays(BigDecimal standardDays) { this.standardDays = standardDays; }
    public BigDecimal getActualDays() { return actualDays; }
    public void setActualDays(BigDecimal actualDays) { this.actualDays = actualDays; }
    public long getInsuranceAllowance() { return insuranceAllowance; }
    public void setInsuranceAllowance(long insuranceAllowance) { this.insuranceAllowance = insuranceAllowance; }
    public TaxMethod getTaxMethod() { return taxMethod; }
    public void setTaxMethod(TaxMethod taxMethod) { this.taxMethod = taxMethod; }
    public long getGrossSalary() { return grossSalary; }
    public void setGrossSalary(long grossSalary) { this.grossSalary = grossSalary; }
    public long getBonus() { return bonus; }
    public void setBonus(long bonus) { this.bonus = bonus; }
    public long getPenalty() { return penalty; }
    public void setPenalty(long penalty) { this.penalty = penalty; }
    public long getInsurance() { return insurance; }
    public void setInsurance(long insurance) { this.insurance = insurance; }
    public int getDependentsCount() { return dependentsCount; }
    public void setDependentsCount(int dependentsCount) { this.dependentsCount = dependentsCount; }
    public long getTaxableIncome() { return taxableIncome; }
    public void setTaxableIncome(long taxableIncome) { this.taxableIncome = taxableIncome; }
    public long getPersonalIncomeTax() { return personalIncomeTax; }
    public void setPersonalIncomeTax(long personalIncomeTax) { this.personalIncomeTax = personalIncomeTax; }
    public long getNetSalary() { return netSalary; }
    public void setNetSalary(long netSalary) { this.netSalary = netSalary; }
}
