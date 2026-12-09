package vn.stu.mvp.contract;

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
import vn.stu.mvp.position.Position;
import vn.stu.mvp.user.User;

/** Hợp đồng lao động của một nhân viên. */
@Entity
@Table(name = "contracts")
public class Contract extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_no", nullable = false, unique = true, length = 30)
    private String contractNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContractType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "position_id")
    private Position position;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(nullable = false)
    private Long salary;

    private Long allowance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContractStatus status = ContractStatus.DRAFT;

    @Column(name = "signed_date")
    private LocalDate signedDate;

    @Column(name = "terminated_date")
    private LocalDate terminatedDate;

    @Column(length = 500)
    private String note;

    @Column(name = "applied_at")
    private Instant appliedAt;

    /** Ngày cuối cùng hợp đồng còn hiệu lực: ngày chấm dứt, nếu không thì ngày hết hạn (trống = không thời hạn). */
    public LocalDate lastDay() {
        return terminatedDate != null ? terminatedDate : endDate;
    }

    /** Hai hợp đồng có khoảng hiệu lực chồng lên nhau không. */
    public boolean overlaps(LocalDate from, LocalDate to) {
        LocalDate last = lastDay();
        return (last == null || !last.isBefore(from)) && (to == null || !startDate.isAfter(to));
    }

    public Long getId() { return id; }
    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public ContractType getType() { return type; }
    public void setType(ContractType type) { this.type = type; }
    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public Long getSalary() { return salary; }
    public void setSalary(Long salary) { this.salary = salary; }
    public Long getAllowance() { return allowance; }
    public void setAllowance(Long allowance) { this.allowance = allowance; }
    public ContractStatus getStatus() { return status; }
    public void setStatus(ContractStatus status) { this.status = status; }
    public LocalDate getSignedDate() { return signedDate; }
    public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }
    public LocalDate getTerminatedDate() { return terminatedDate; }
    public void setTerminatedDate(LocalDate terminatedDate) { this.terminatedDate = terminatedDate; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getAppliedAt() { return appliedAt; }
    public void setAppliedAt(Instant appliedAt) { this.appliedAt = appliedAt; }
}
