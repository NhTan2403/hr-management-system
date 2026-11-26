package vn.stu.mvp.leave;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;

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

    public record Person(Long id, String name, String email) {
    }

    public record LeaveResponse(Long id, Person user, LeaveRequest.Type type, LocalDate startDate,
                                LocalDate endDate, long days, String reason, LeaveRequest.Status status,
                                String reviewNote, Person reviewedBy, Instant reviewedAt, Instant createdAt) {

        static LeaveResponse from(LeaveRequest l) {
            return new LeaveResponse(l.getId(), person(l.getUser()), l.getType(), l.getStartDate(),
                    l.getEndDate(), l.days(), l.getReason(), l.getStatus(), l.getReviewNote(),
                    person(l.getReviewedBy()), l.getReviewedAt(), l.getCreatedAt());
        }

        private static Person person(vn.stu.mvp.user.User u) {
            return u == null ? null : new Person(u.getId(), u.getName(), u.getEmail());
        }
    }

    /** Số đơn của một người theo trạng thái, cho trang chủ phía nhân viên. */
    public record MySummary(long pending, long approved, long rejected) {
    }
}
