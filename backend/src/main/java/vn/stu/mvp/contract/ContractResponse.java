package vn.stu.mvp.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

/**
 * Hợp đồng. daysLeft: số ngày còn lại tới ngày hết hạn (chỉ với hợp đồng đang hiệu lực có thời hạn).
 * applied: lương, phụ cấp, vị trí của hợp đồng đã được cập nhật vào hồ sơ.
 */
public record ContractResponse(Long id, String contractNo, Employee employee, ContractType type, Ref position,
                               LocalDate startDate, LocalDate endDate, Long salary, Long allowance,
                               ContractStatus status, LocalDate signedDate, LocalDate terminatedDate, String note,
                               boolean applied, Long daysLeft, Instant createdAt, Instant updatedAt) {

    public record Employee(Long id, String name, String employeeCode, String avatar, Ref department, Ref position) {
        static Employee from(User u) {
            return new Employee(u.getId(), u.getName(), u.getEmployeeCode(), u.getAvatar(),
                    u.getDepartment() == null ? null : new Ref(u.getDepartment().getId(), u.getDepartment().getName()),
                    u.getPosition() == null ? null : new Ref(u.getPosition().getId(), u.getPosition().getName()));
        }
    }

    public static ContractResponse from(Contract c, LocalDate today) {
        Long daysLeft = c.getStatus() == ContractStatus.ACTIVE && c.getEndDate() != null
                ? ChronoUnit.DAYS.between(today, c.getEndDate()) : null;
        return new ContractResponse(c.getId(), c.getContractNo(), Employee.from(c.getUser()), c.getType(),
                c.getPosition() == null ? null : new Ref(c.getPosition().getId(), c.getPosition().getName()),
                c.getStartDate(), c.getEndDate(), c.getSalary(), c.getAllowance(), c.getStatus(), c.getSignedDate(),
                c.getTerminatedDate(), c.getNote(), c.getAppliedAt() != null, daysLeft, c.getCreatedAt(),
                c.getUpdatedAt());
    }
}
