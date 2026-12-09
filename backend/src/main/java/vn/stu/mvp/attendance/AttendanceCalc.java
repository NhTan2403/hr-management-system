package vn.stu.mvp.attendance;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Tính trễ, sớm và công của một ngày theo ca (DESIGN_V3 – M5).
 * - Trễ = giờ vào − (giờ bắt đầu ca + số phút cho phép trễ), không âm.
 * - Sớm = giờ kết thúc ca − giờ ra, không âm.
 * - Công: 0 nếu thiếu giờ vào hoặc giờ ra, hoặc không có mặt trong giờ ca;
 *   0,5 nếu số phút trễ + sớm từ một nửa thời gian làm việc của ca trở lên (ca 8 tiếng: từ 4 tiếng); còn lại 1.
 */
public final class AttendanceCalc {

    public static final BigDecimal FULL = new BigDecimal("1.00");
    public static final BigDecimal HALF = new BigDecimal("0.50");
    public static final BigDecimal NONE = new BigDecimal("0.00");

    public record Result(int lateMinutes, int earlyMinutes, BigDecimal workValue) {
    }

    private AttendanceCalc() {
    }

    public static Result compute(Shift shift, LocalDate date, Instant checkIn, Instant checkOut, ZoneId zone) {
        if (checkIn == null) return new Result(0, 0, NONE);
        LocalDateTime start = date.atTime(shift.getStartTime());
        LocalDateTime end = date.atTime(shift.getEndTime());
        long span = Duration.between(start, end).toMinutes();
        LocalDateTime in = LocalDateTime.ofInstant(checkIn, zone);
        int late = (int) clamp(Duration.between(start.plusMinutes(shift.getLateGraceMinutes()), in).toMinutes(), span);
        if (checkOut == null) return new Result(late, 0, NONE);
        LocalDateTime out = LocalDateTime.ofInstant(checkOut, zone);
        int early = (int) clamp(Duration.between(out, end).toMinutes(), span);
        if (!out.isAfter(start) || !in.isBefore(end)) return new Result(late, early, NONE);
        BigDecimal value = (late + early) * 2L >= shift.workMinutes() ? HALF : FULL;
        return new Result(late, early, value);
    }

    private static long clamp(long minutes, long max) {
        return Math.max(0, Math.min(minutes, max));
    }
}
