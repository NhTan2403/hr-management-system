package vn.stu.mvp.contract;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chạy lúc 1 giờ sáng (giờ Việt Nam) và mỗi lần backend khởi động: gói miễn phí trên host ngủ khi không có
 * người dùng nên có thể bỏ lỡ giờ chạy; việc này làm lại bao nhiêu lần cũng cho cùng kết quả.
 */
@Component
public class ContractJob {

    private static final Logger log = LoggerFactory.getLogger(ContractJob.class);

    private final ContractService service;

    public ContractJob(ContractService service) {
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        int[] done = service.runDaily();
        if (done[0] + done[1] > 0) {
            log.info("Hợp đồng: áp dụng {} hợp đồng tới ngày hiệu lực, chuyển {} hợp đồng sang hết hạn", done[0], done[1]);
        }
    }
}
