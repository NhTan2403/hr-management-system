package vn.stu.mvp.reward;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

public final class RewardDtos {

    private RewardDtos() {
    }

    public record RewardRequest(
            @NotNull(message = "Vui lòng chọn nhân viên") Long userId,
            @NotNull(message = "Vui lòng chọn loại") RewardKind kind,
            @NotBlank(message = "Vui lòng nhập nội dung")
            @Size(max = 200, message = "Nội dung tối đa 200 ký tự") String title,
            @NotNull(message = "Vui lòng chọn ngày quyết định") LocalDate decisionDate,
            @NotNull(message = "Vui lòng nhập số tiền (0 nếu không có)")
            @Min(value = 0, message = "Số tiền không được âm") Long amount,
            @Pattern(regexp = "^$|^\\d{4}-(0[1-9]|1[0-2])$", message = "Tháng lương dạng YYYY-MM") String payrollMonth,
            @Size(max = 1000, message = "Mô tả tối đa 1000 ký tự") String description) {
    }

    public record Employee(Long id, String employeeCode, String name, String avatar, Ref department) {

        static Employee of(User u) {
            return new Employee(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                    u.getDepartment() == null ? null : new Ref(u.getDepartment().getId(), u.getDepartment().getName()));
        }
    }

    /** locked: tháng lương của khoản này đã chốt (không sửa / xóa được). */
    public record RewardResponse(Long id, Employee employee, RewardKind kind, String title, LocalDate decisionDate,
                                 long amount, String payrollMonth, String description, Ref createdBy, boolean locked,
                                 Instant createdAt) {

        static RewardResponse from(RewardDiscipline r, boolean locked) {
            return new RewardResponse(r.getId(), Employee.of(r.getUser()), r.getKind(), r.getTitle(), r.getDecisionDate(),
                    r.getAmount(), r.getPayrollMonth(), r.getDescription(),
                    r.getCreatedBy() == null ? null : new Ref(r.getCreatedBy().getId(), r.getCreatedBy().getName()),
                    locked, r.getCreatedAt());
        }
    }

    public record Summary(long rewardCount, long rewardAmount, long disciplineCount, long disciplineAmount) {
    }
}
