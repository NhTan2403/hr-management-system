package vn.stu.mvp.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Quy tắc tính trễ / sớm / công theo ca hành chính 08:00–17:00, nghỉ 60 phút, cho phép trễ 5 phút. */
class AttendanceCalcTest {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    static Shift office() {
        Shift s = new Shift();
        s.setStartTime(LocalTime.of(8, 0));
        s.setEndTime(LocalTime.of(17, 0));
        s.setBreakMinutes(60);
        s.setLateGraceMinutes(5);
        return s;
    }

    static Instant at(int h, int m) {
        return DAY.atTime(h, m).atZone(ZONE).toInstant();
    }

    static AttendanceCalc.Result calc(Instant in, Instant out) {
        return AttendanceCalc.compute(office(), DAY, in, out, ZONE);
    }

    @Test
    void onTimeOrWithinGraceIsFullDay() {
        assertThat(calc(at(7, 50), at(17, 10))).isEqualTo(new AttendanceCalc.Result(0, 0, AttendanceCalc.FULL));
        assertThat(calc(at(8, 5), at(17, 0))).isEqualTo(new AttendanceCalc.Result(0, 0, AttendanceCalc.FULL));
    }

    @Test
    void lateAndEarlyAreCountedButStillFullDayBelowHalf() {
        assertThat(calc(at(8, 20), at(16, 30))).isEqualTo(new AttendanceCalc.Result(15, 30, AttendanceCalc.FULL));
    }

    @Test
    void missingHalfTheShiftIsHalfDay() {
        // Vào 12:05: trễ 240 phút = một nửa 480 phút làm việc
        assertThat(calc(at(12, 5), at(17, 0)).workValue()).isEqualTo(AttendanceCalc.HALF);
        assertThat(calc(at(8, 0), at(12, 0)).workValue()).isEqualTo(AttendanceCalc.HALF);
    }

    @Test
    void missingCheckInOrOutOrOutsideShiftIsZero() {
        assertThat(calc(null, null)).isEqualTo(new AttendanceCalc.Result(0, 0, AttendanceCalc.NONE));
        assertThat(calc(at(8, 30), null)).isEqualTo(new AttendanceCalc.Result(25, 0, AttendanceCalc.NONE));
        assertThat(calc(at(17, 30), at(18, 0)).workValue()).isEqualTo(AttendanceCalc.NONE);
    }
}
