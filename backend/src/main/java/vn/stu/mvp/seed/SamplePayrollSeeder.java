package vn.stu.mvp.seed;

import java.time.YearMonth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.payroll.PayrollDtos.CreateRequest;
import vn.stu.mvp.payroll.PayrollDtos.PeriodResponse;
import vn.stu.mvp.payroll.PayrollPeriodRepository;
import vn.stu.mvp.payroll.PayrollService;
import vn.stu.mvp.user.UserRepository;

/**
 * Kỳ lương mẫu: tháng trước, tính bằng chính nghiệp vụ tính lương từ bảng công mẫu và hồ sơ mẫu, rồi chốt
 * (người chốt: trưởng phòng nhân sự mẫu). Số liệu vì vậy khớp với bảng công, hợp đồng, quyết định.
 * Chỉ thêm khi chưa có kỳ lương nào.
 */
@Component
public class SamplePayrollSeeder {

    private static final Logger log = LoggerFactory.getLogger(SamplePayrollSeeder.class);

    private final PayrollPeriodRepository periods;
    private final PayrollService payroll;
    private final UserRepository users;

    public SamplePayrollSeeder(PayrollPeriodRepository periods, PayrollService payroll, UserRepository users) {
        this.periods = periods;
        this.payroll = payroll;
        this.users = users;
    }

    @Transactional
    public void seed() {
        Long hrHead = users.findByEmail("maianh.tran@saomai.vn").map(u -> u.getId()).orElse(null);
        if (hrHead == null) return;
        YearMonth last = YearMonth.from(ContractService.today()).minusMonths(1);
        // Đã có kỳ lương tháng trước (thật hoặc mẫu) thì không tạo, không sửa
        if (periods.existsByYearAndMonth(last.getYear(), last.getMonthValue())) {
            log.info("Đã có kỳ lương tháng {}/{}: bỏ qua kỳ lương mẫu", last.getMonthValue(), last.getYear());
            return;
        }
        PeriodResponse p = payroll.create(new CreateRequest(last.getYear(), last.getMonthValue()));
        payroll.lock(p.id(), hrHead);
        log.info("Đã thêm kỳ lương mẫu tháng {}/{} ({} phiếu lương, đã chốt)", last.getMonthValue(), last.getYear(), p.headcount());
    }
}
