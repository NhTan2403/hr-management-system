package vn.stu.mvp.attendance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.leave.LeaveRequest;

public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    /** Một ngày đã chấm. Giờ vào / ra theo giờ Việt Nam, làm tròn tới phút. */
    public record DayRecord(Long id, LocalDate date, String shiftCode, LocalTime checkIn, LocalTime checkOut,
                            int lateMinutes, int earlyMinutes, BigDecimal workValue, String note) {
    }

    public record Employee(Long id, String employeeCode, String name, String avatar, String department,
                           String position) {
    }

    /**
     * Tổng hợp tháng. workDays: công chấm được; annualLeaveDays: nghỉ phép năm (có lương);
     * payableDays = workDays + annualLeaveDays (công tính lương); absentDays: ngày làm việc đã qua không chấm, không có đơn nghỉ.
     */
    public record Totals(BigDecimal workDays, BigDecimal annualLeaveDays, BigDecimal sickLeaveDays,
                         BigDecimal unpaidLeaveDays, BigDecimal payableDays, int lateCount, int lateMinutes,
                         int earlyCount, int earlyMinutes, int missingCheckOut, int absentDays) {
    }

    /** leaves: ngày làm việc có đơn nghỉ đã duyệt → loại nghỉ. Người đang tạm nghỉ (ON_LEAVE) không tính vắng. */
    public record Row(Employee employee, vn.stu.mvp.user.EmployeeStatus status, String shift, LocalDate startDate, LocalDate resignDate,
                      List<DayRecord> records, Map<LocalDate, LeaveRequest.Type> leaves, Totals totals) {
    }

    /** Bảng công tháng: thông tin tháng + một trang nhân viên (meta giống PageResponse). */
    public record Timesheet(String month, int standardDays, LocalDate today, Map<LocalDate, String> holidays,
                            PageResponse.Meta meta, List<Row> result) {
    }

    /** Trạng thái hôm nay trên trang chấm công của nhân viên. */
    public record Today(LocalDate date, boolean workingDay, String offReason, ShiftDtos.ShiftResponse shift,
                        DayRecord record, boolean canCheckIn, boolean canCheckOut) {
    }

    public record MyMonth(String month, int standardDays, Map<LocalDate, String> holidays, Today today, Row row) {
    }

    /** Phòng nhân sự thêm công cho ngày nhân viên chưa chấm (quên chấm, chấm hộ khi đi công tác…). */
    public record CreateRequest(
            @NotNull(message = "Vui lòng chọn nhân viên") Long userId,
            @NotNull(message = "Vui lòng chọn ngày") LocalDate workDate,
            LocalTime checkIn,
            LocalTime checkOut,
            @NotBlank(message = "Vui lòng ghi lý do sửa công")
            @Size(max = 255, message = "Lý do tối đa 255 ký tự") String note) {
    }

    public record UpdateRequest(
            LocalTime checkIn,
            LocalTime checkOut,
            @NotBlank(message = "Vui lòng ghi lý do sửa công")
            @Size(max = 255, message = "Lý do tối đa 255 ký tự") String note) {
    }
}
