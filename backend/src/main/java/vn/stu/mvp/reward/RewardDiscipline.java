package vn.stu.mvp.reward;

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
import java.time.LocalDate;
import java.time.YearMonth;
import vn.stu.mvp.common.AuditedEntity;
import vn.stu.mvp.user.User;

/**
 * Một khen thưởng hoặc vi phạm trong hồ sơ. amount: tiền thưởng, hoặc (vi phạm) khoản bồi thường thiệt hại
 * khấu trừ vào lương; 0 nếu không có tiền. payrollMonth (YYYY-MM): tháng đưa vào kỳ lương.
 */
@Entity
@Table(name = "rewards_disciplines")
public class RewardDiscipline extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RewardKind kind;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "decision_date", nullable = false)
    private LocalDate decisionDate;

    @Column(nullable = false)
    private long amount;

    @Column(name = "payroll_month", length = 7, columnDefinition = "char(7)")
    private String payrollMonth;

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    public YearMonth month() {
        return payrollMonth == null ? null : YearMonth.parse(payrollMonth);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public RewardKind getKind() { return kind; }
    public void setKind(RewardKind kind) { this.kind = kind; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getDecisionDate() { return decisionDate; }
    public void setDecisionDate(LocalDate decisionDate) { this.decisionDate = decisionDate; }
    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }
    public String getPayrollMonth() { return payrollMonth; }
    public void setPayrollMonth(String payrollMonth) { this.payrollMonth = payrollMonth; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
}
