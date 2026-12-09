package vn.stu.mvp.decision;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.user.User;

public final class DecisionDtos {

    private DecisionDtos() {
    }

    /**
     * Đề xuất quyết định. userId bỏ qua khi nhân viên tự đề xuất (/api/me/decisions).
     * newDepartmentId / newPositionId / newSalary trống = giữ nguyên.
     */
    public record DecisionRequest(
            Long userId,
            @NotNull(message = "Vui lòng chọn loại quyết định") DecisionType type,
            Long newDepartmentId,
            Long newPositionId,
            @Min(value = 0, message = "Lương không được âm") Long newSalary,
            @NotNull(message = "Vui lòng chọn ngày hiệu lực") LocalDate effectiveDate,
            @NotBlank(message = "Vui lòng nhập lý do")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason) {
    }

    public record ReviewRequest(@Size(max = 255, message = "Ghi chú tối đa 255 ký tự") String note) {
    }

    public record Employee(Long id, String employeeCode, String name, String avatar, Ref department, Ref position) {

        static Employee of(User u) {
            return new Employee(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(), ref(u.getDepartment()),
                    ref(u.getPosition()));
        }
    }

    /**
     * Một quyết định. oldSalary / newSalary là null với người không được xem lương
     * (Trưởng phòng chỉ thấy lương mới của đề xuất do chính mình lập).
     */
    public record DecisionResponse(Long id, String decisionNo, Employee employee, DecisionType type,
                                   Ref oldDepartment, Ref newDepartment, Ref oldPosition, Ref newPosition,
                                   Long oldSalary, Long newSalary, boolean salaryVisible, LocalDate effectiveDate,
                                   String reason, DecisionStatus status, Ref proposedBy, Ref reviewedBy,
                                   Instant reviewedAt, String reviewNote, Instant appliedAt, Instant createdAt) {

        static DecisionResponse from(CareerDecision d, boolean showOld, boolean showNew) {
            return new DecisionResponse(d.getId(), d.getDecisionNo(), Employee.of(d.getUser()), d.getType(),
                    ref(d.getOldDepartment()), ref(d.getNewDepartment()), ref(d.getOldPosition()), ref(d.getNewPosition()),
                    showOld ? d.getOldSalary() : null, showNew ? d.getNewSalary() : null, showOld,
                    d.getEffectiveDate(), d.getReason(), d.getStatus(), ref(d.getProposedBy()), ref(d.getReviewedBy()),
                    d.getReviewedAt(), d.getReviewNote(), d.getAppliedAt(), d.getCreatedAt());
        }
    }

    /** Một mốc lương: từ hợp đồng (CONTRACT) hoặc quyết định (DECISION). */
    public record SalaryPoint(LocalDate date, Long salary, String source, String label) {
    }

    public record Stats(long pending, long approved, long applied, long rejected) {
    }

    static Ref ref(Department d) {
        return d == null ? null : new Ref(d.getId(), d.getName());
    }

    static Ref ref(Position p) {
        return p == null ? null : new Ref(p.getId(), p.getName());
    }

    static Ref ref(User u) {
        return u == null ? null : new Ref(u.getId(), u.getName());
    }
}
