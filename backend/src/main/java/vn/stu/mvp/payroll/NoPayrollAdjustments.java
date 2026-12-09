package vn.stu.mvp.payroll;

import java.time.YearMonth;
import java.util.Collection;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Mặc định khi chưa có module Khen thưởng & vi phạm: không có thưởng / phạt. */
@Configuration
public class NoPayrollAdjustments {

    @Bean
    @ConditionalOnMissingBean(PayrollAdjustments.class)
    PayrollAdjustments noAdjustments() {
        return (Collection<Long> userIds, YearMonth month) -> Map.of();
    }
}
