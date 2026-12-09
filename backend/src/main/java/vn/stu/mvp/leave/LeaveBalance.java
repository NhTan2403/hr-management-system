package vn.stu.mvp.leave;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Quỹ phép năm của một nhân viên trong một năm. Chỉ quản lý phép năm (nghỉ ốm, không lương không trừ quỹ).
 * used_days luôn tính lại từ các đơn phép năm đã duyệt, không sửa tay.
 */
@Entity
@Table(name = "leave_balances")
public class LeaveBalance extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private int year;

    @Column(name = "entitled_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal entitledDays;

    @Column(name = "used_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal usedDays = BigDecimal.ZERO;

    public BigDecimal remaining() {
        return entitledDays.subtract(usedDays);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public BigDecimal getEntitledDays() { return entitledDays; }
    public void setEntitledDays(BigDecimal entitledDays) { this.entitledDays = entitledDays; }
    public BigDecimal getUsedDays() { return usedDays; }
    public void setUsedDays(BigDecimal usedDays) { this.usedDays = usedDays; }
}
