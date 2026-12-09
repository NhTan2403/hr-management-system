package vn.stu.mvp.leave;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

public final class LeaveDtos {

    private LeaveDtos() {
    }

    public record LeaveCreateRequest(
            @NotNull(message = "Vui lòng chọn loại nghỉ") LeaveRequest.Type type,
            @NotNull(message = "Vui lòng chọn ngày bắt đầu") LocalDate startDate,
            @NotNull(message = "Vui lòng chọn ngày kết thúc") LocalDate endDate,
            @NotBlank(message = "Vui lòng nhập lý do")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason) {
    }

    public record ReviewRequest(@Size(max = 255, message = "Ghi chú tối đa 255 ký tự") String note) {
    }

    /** Người gửi / người duyệt: đủ để hiện tên, ảnh, phòng ban. */
    public record Person(Long id, String name, String email, String employeeCode, String avatar, Ref department) {

        static Person of(User u) {
            if (u == null) return null;
            Ref dept = u.getDepartment() == null ? null : new Ref(u.getDepartment().getId(), u.getDepartment().getName());
            return new Person(u.getId(), u.getName(), u.getEmail(), u.getEmployeeCode(), u.getAvatar(), dept);
        }
    }

    /** days: số ngày theo lịch; workingDays: số ngày làm việc (trừ phép năm theo số này). */
    public record LeaveResponse(Long id, Person user, LeaveRequest.Type type, LocalDate startDate,
                                LocalDate endDate, long days, BigDecimal workingDays, String reason,
                                LeaveRequest.Status status, String reviewNote, Person reviewedBy, Instant reviewedAt,
                                Instant createdAt) {

        static LeaveResponse from(LeaveRequest l) {
            return new LeaveResponse(l.getId(), Person.of(l.getUser()), l.getType(), l.getStartDate(),
                    l.getEndDate(), l.days(), l.getWorkingDays(), l.getReason(), l.getStatus(), l.getReviewNote(),
                    Person.of(l.getReviewedBy()), l.getReviewedAt(), l.getCreatedAt());
        }
    }

    /** Một đơn trên lịch nghỉ của phòng (nhân viên xem): không có lý do nghỉ. */
    public record TeamLeave(Long id, Ref user, String avatar, LeaveRequest.Type type, LocalDate startDate,
                            LocalDate endDate, BigDecimal workingDays) {

        static TeamLeave from(LeaveRequest l) {
            return new TeamLeave(l.getId(), new Ref(l.getUser().getId(), l.getUser().getName()), l.getUser().getAvatar(),
                    l.getType(), l.getStartDate(), l.getEndDate(), l.getWorkingDays());
        }
    }

    /** Số đơn của một người theo trạng thái, cho trang chủ phía nhân viên. */
    public record MySummary(long pending, long approved, long rejected) {
    }

    /** Xem trước số ngày làm việc của một khoảng ngày (form gửi đơn). */
    public record DaysPreview(int workingDays, java.util.Map<LocalDate, String> holidays) {
    }

    /**
     * Quỹ phép năm. eligible = false: không có phép năm (thực tập sinh) — các số bằng 0.
     * pendingDays: đơn phép năm đang chờ duyệt (đã giữ chỗ); available = còn lại − đang chờ.
     */
    public record BalanceResponse(Long id, Person user, int year, boolean eligible, BigDecimal entitledDays,
                                  BigDecimal usedDays, BigDecimal pendingDays, BigDecimal remainingDays,
                                  BigDecimal availableDays, BigDecimal defaultDays) {
    }

    public record BalanceUpdateRequest(
            @NotNull(message = "Vui lòng nhập số ngày phép được cấp")
            @DecimalMin(value = "0", message = "Số ngày phép không được âm")
            @DecimalMax(value = "60", message = "Số ngày phép tối đa 60") BigDecimal entitledDays) {
    }
}
