package vn.stu.mvp.attendance;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public final class ShiftDtos {

    private ShiftDtos() {
    }

    public record ShiftRequest(
            @NotBlank(message = "Vui lòng nhập mã ca")
            @Size(max = 20, message = "Mã ca tối đa 20 ký tự")
            @Pattern(regexp = "[A-Za-z0-9_-]+", message = "Mã ca chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới") String code,
            @NotBlank(message = "Vui lòng nhập tên ca")
            @Size(max = 100, message = "Tên ca tối đa 100 ký tự") String name,
            @NotNull(message = "Vui lòng nhập giờ bắt đầu") LocalTime startTime,
            @NotNull(message = "Vui lòng nhập giờ kết thúc") LocalTime endTime,
            @NotNull(message = "Vui lòng nhập số phút nghỉ giữa ca")
            @Min(value = 0, message = "Số phút nghỉ không được âm")
            @Max(value = 240, message = "Nghỉ giữa ca tối đa 240 phút") Integer breakMinutes,
            @NotNull(message = "Vui lòng nhập số phút cho phép trễ")
            @Min(value = 0, message = "Số phút cho phép trễ không được âm")
            @Max(value = 120, message = "Cho phép trễ tối đa 120 phút") Integer lateGraceMinutes) {
    }

    public record ShiftResponse(Long id, String code, String name, LocalTime startTime, LocalTime endTime,
                                int breakMinutes, int lateGraceMinutes, int workMinutes, Instant createdAt) {

        public static ShiftResponse from(Shift s) {
            return s == null ? null : new ShiftResponse(s.getId(), s.getCode(), s.getName(), s.getStartTime(),
                    s.getEndTime(), s.getBreakMinutes(), s.getLateGraceMinutes(), s.workMinutes(), s.getCreatedAt());
        }
    }

    public record HolidayRequest(
            @NotNull(message = "Vui lòng chọn ngày") LocalDate holidayDate,
            @NotBlank(message = "Vui lòng nhập tên ngày lễ")
            @Size(max = 100, message = "Tên ngày lễ tối đa 100 ký tự") String name) {
    }

    public record HolidayResponse(Long id, LocalDate holidayDate, String name, boolean weekend) {

        public static HolidayResponse from(Holiday h) {
            return new HolidayResponse(h.getId(), h.getHolidayDate(), h.getName(), WorkCalendar.isWeekend(h.getHolidayDate()));
        }
    }
}
