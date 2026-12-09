package vn.stu.mvp.payroll;

import java.time.YearMonth;
import java.util.Collection;
import java.util.Map;

/**
 * Thưởng / phạt có tiền đưa vào kỳ lương của một tháng (module Khen thưởng & vi phạm cung cấp).
 * Chưa có module đó thì mọi người 0 đồng.
 */
public interface PayrollAdjustments {

    record Amounts(long bonus, long penalty) {
    }

    Map<Long, Amounts> forMonth(Collection<Long> userIds, YearMonth month);
}
