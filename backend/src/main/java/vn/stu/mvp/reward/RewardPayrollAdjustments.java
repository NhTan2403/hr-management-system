package vn.stu.mvp.reward;

import java.time.YearMonth;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.stu.mvp.payroll.PayrollAdjustments;

/** Nối khen thưởng / vi phạm có tiền vào kỳ lương của tháng ghi ở payroll_month. */
@Component
public class RewardPayrollAdjustments implements PayrollAdjustments {

    private final RewardDisciplineRepository repository;

    public RewardPayrollAdjustments(RewardDisciplineRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<Long, Amounts> forMonth(Collection<Long> userIds, YearMonth month) {
        Map<Long, long[]> sums = new HashMap<>();
        if (userIds.isEmpty()) return Map.of();
        for (Object[] row : repository.sumByUserAndKind(month.toString(), userIds)) {
            long[] s = sums.computeIfAbsent((Long) row[0], k -> new long[2]);
            s[row[1] == RewardKind.REWARD ? 0 : 1] += ((Number) row[2]).longValue();
        }
        Map<Long, Amounts> result = new HashMap<>();
        sums.forEach((id, s) -> result.put(id, new Amounts(s[0], s[1])));
        return result;
    }
}
