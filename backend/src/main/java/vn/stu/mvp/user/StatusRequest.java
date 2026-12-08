package vn.stu.mvp.user;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Đổi tình trạng làm việc. Nghỉ việc (RESIGNED) bắt buộc có ngày nghỉ và lý do. */
public record StatusRequest(
        @NotNull(message = "Vui lòng chọn tình trạng") EmployeeStatus status,
        LocalDate date,
        @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason) {
}
