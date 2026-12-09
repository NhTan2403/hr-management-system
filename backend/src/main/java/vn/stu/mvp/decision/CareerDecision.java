package vn.stu.mvp.decision;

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
import java.time.Instant;
import java.time.LocalDate;
import vn.stu.mvp.common.AuditedEntity;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.user.User;

/**
 * Quyết định nhân sự cho một nhân viên. old_* chụp lại lúc lập đề xuất; new_* trống nghĩa là giữ nguyên.
 * Áp dụng = chép phòng ban, vị trí, lương mới vào hồ sơ (users).
 */
@Entity
@Table(name = "career_decisions")
public class CareerDecision extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_no", unique = true, length = 30)
    private String decisionNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DecisionType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "old_department_id")
    private Department oldDepartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_department_id")
    private Department newDepartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "old_position_id")
    private Position oldPosition;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_position_id")
    private Position newPosition;

    @Column(name = "old_salary")
    private Long oldSalary;

    @Column(name = "new_salary")
    private Long newSalary;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DecisionStatus status = DecisionStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proposed_by", nullable = false)
    private User proposedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_note", length = 255)
    private String reviewNote;

    @Column(name = "applied_at")
    private Instant appliedAt;

    /** Phòng ban sau quyết định (không đổi thì là phòng cũ). */
    public Department targetDepartment() {
        return newDepartment != null ? newDepartment : oldDepartment;
    }

    /** Vị trí sau quyết định. */
    public Position targetPosition() {
        return newPosition != null ? newPosition : oldPosition;
    }

    /** Lương sau quyết định. */
    public Long targetSalary() {
        return newSalary != null ? newSalary : oldSalary;
    }

    /** Lương sau quyết định nằm trong khung lương của vị trí sau quyết định. */
    public boolean targetPositionAccepts() {
        Position p = targetPosition();
        return p == null || p.acceptsSalary(targetSalary());
    }

    public Long getId() { return id; }
    public String getDecisionNo() { return decisionNo; }
    public void setDecisionNo(String decisionNo) { this.decisionNo = decisionNo; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public DecisionType getType() { return type; }
    public void setType(DecisionType type) { this.type = type; }
    public Department getOldDepartment() { return oldDepartment; }
    public void setOldDepartment(Department oldDepartment) { this.oldDepartment = oldDepartment; }
    public Department getNewDepartment() { return newDepartment; }
    public void setNewDepartment(Department newDepartment) { this.newDepartment = newDepartment; }
    public Position getOldPosition() { return oldPosition; }
    public void setOldPosition(Position oldPosition) { this.oldPosition = oldPosition; }
    public Position getNewPosition() { return newPosition; }
    public void setNewPosition(Position newPosition) { this.newPosition = newPosition; }
    public Long getOldSalary() { return oldSalary; }
    public void setOldSalary(Long oldSalary) { this.oldSalary = oldSalary; }
    public Long getNewSalary() { return newSalary; }
    public void setNewSalary(Long newSalary) { this.newSalary = newSalary; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public DecisionStatus getStatus() { return status; }
    public void setStatus(DecisionStatus status) { this.status = status; }
    public User getProposedBy() { return proposedBy; }
    public void setProposedBy(User proposedBy) { this.proposedBy = proposedBy; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public Instant getAppliedAt() { return appliedAt; }
    public void setAppliedAt(Instant appliedAt) { this.appliedAt = appliedAt; }
}
