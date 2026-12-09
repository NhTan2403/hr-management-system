package vn.stu.mvp.leave;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import vn.stu.mvp.user.EmploymentType;
import vn.stu.mvp.user.User;

/**
 * Số ngày phép năm được cấp (DESIGN_V3 – M6):
 * - 12 ngày, cộng 1 ngày cho mỗi đủ 5 năm thâm niên (tính tới ngày 1/1 của năm đó);
 * - người vào làm trong năm: tính theo số tháng còn lại, kể cả tháng vào làm, làm tròn tới 0,5 ngày;
 * - thực tập sinh không có phép năm (vẫn gửi được đơn nghỉ không lương / nghỉ ốm).
 */
public final class LeavePolicy {

    public static final int BASE_DAYS = 12;
    public static final int YEARS_PER_BONUS = 5;

    private LeavePolicy() {
    }

    /** Rỗng = không có phép năm trong năm này (thực tập sinh, hoặc chưa vào làm). */
    public static Optional<BigDecimal> entitlement(User user, int year) {
        if (user.getEmploymentType() == EmploymentType.INTERN) return Optional.empty();
        LocalDate start = user.getStartDate();
        if (start == null || start.getYear() < year) {
            long seniority = start == null ? 0 : ChronoUnit.YEARS.between(start, LocalDate.of(year, 1, 1));
            return Optional.of(BigDecimal.valueOf(BASE_DAYS + seniority / YEARS_PER_BONUS).setScale(1));
        }
        if (start.getYear() > year) return Optional.empty();
        int months = 12 - start.getMonthValue() + 1;
        double days = BASE_DAYS * months / 12.0;
        return Optional.of(BigDecimal.valueOf(Math.round(days * 2) / 2.0).setScale(1, RoundingMode.HALF_UP));
    }
}
