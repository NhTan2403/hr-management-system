package vn.stu.mvp.announcement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

public final class AnnouncementDtos {

    private AnnouncementDtos() {
    }

    /** publishedAt: trống = lưu nháp; thời điểm đã qua = đăng ngay; tương lai = hẹn giờ. */
    public record AnnouncementRequest(
            @NotBlank(message = "Vui lòng nhập tiêu đề")
            @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự") String title,
            @NotBlank(message = "Vui lòng nhập nội dung")
            @Size(max = 20000, message = "Nội dung tối đa 20.000 ký tự") String content,
            @NotNull(message = "Vui lòng chọn loại") AnnouncementCategory category,
            boolean pinned,
            LocalDateTime publishedAt,
            LocalDate effectiveDate) {
    }

    /** Trạng thái tính từ publishedAt so với hiện tại. */
    public enum Status { DRAFT, SCHEDULED, PUBLISHED }

    /**
     * readCount / audience: số nhân viên đã xác nhận đọc / số nhân viên đang làm việc (chỉ trả cho Phòng nhân sự).
     * read: người đang xem đã xác nhận đọc chưa (chỉ trả ở /api/me).
     */
    public record AnnouncementResponse(Long id, String title, String content, AnnouncementCategory category, boolean pinned,
                                       LocalDateTime publishedAt, LocalDate effectiveDate, Status status, Ref createdBy,
                                       Instant createdAt, Instant updatedAt, Long readCount, Long audience, Boolean read) {

        static AnnouncementResponse from(Announcement a, LocalDateTime now, Long readCount, Long audience, Boolean read) {
            Status status = a.getPublishedAt() == null ? Status.DRAFT
                    : a.getPublishedAt().isAfter(now) ? Status.SCHEDULED : Status.PUBLISHED;
            return new AnnouncementResponse(a.getId(), a.getTitle(), a.getContent(), a.getCategory(), a.isPinned(),
                    a.getPublishedAt(), a.getEffectiveDate(), status,
                    a.getCreatedBy() == null ? null : new Ref(a.getCreatedBy().getId(), a.getCreatedBy().getName()),
                    a.getCreatedAt(), a.getUpdatedAt(), readCount, audience, read);
        }
    }

    public record Reader(Long id, String employeeCode, String name, String avatar, String department, LocalDateTime readAt) {

        static Reader of(User u, LocalDateTime readAt) {
            return new Reader(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                    u.getDepartment() == null ? null : u.getDepartment().getName(), readAt);
        }
    }

    /** Ai đã đọc (mới nhất trước), ai chưa đọc (trong số nhân viên đang làm việc). */
    public record Reads(List<Reader> read, List<Reader> unread) {
    }
}
