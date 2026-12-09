package vn.stu.mvp.leave;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.stu.mvp.contract.ContractService;

/**
 * Chạy lúc 1 giờ sáng (giờ Việt Nam) và mỗi lần khởi động: tạo quỹ phép năm cho nhân viên chưa có
 * (đầu năm, hoặc người mới vào làm) và tính bù số ngày làm việc cho đơn cũ. Chạy lại nhiều lần không sao.
 */
@Component
public class LeaveJob {

    private static final Logger log = LoggerFactory.getLogger(LeaveJob.class);

    private final LeaveBalanceService balances;
    private final LeaveService leaves;

    public LeaveJob(LeaveBalanceService balances, LeaveService leaves) {
        this.balances = balances;
        this.leaves = leaves;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        int filled = leaves.backfillWorkingDays();
        if (filled > 0) log.info("Nghỉ phép: tính bù số ngày làm việc cho {} đơn cũ", filled);
        int cleaned = balances.cleanSystemAccounts();
        if (cleaned > 0) log.info("Nghỉ phép: xóa {} quỹ phép của tài khoản hệ thống", cleaned);
        run();
    }

    @Scheduled(cron = "0 5 1 * * *", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        int created = balances.ensureAll(ContractService.today().getYear());
        if (created > 0) log.info("Nghỉ phép: tạo quỹ phép năm cho {} nhân viên", created);
    }
}
