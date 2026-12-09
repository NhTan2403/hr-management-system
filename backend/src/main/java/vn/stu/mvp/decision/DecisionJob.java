package vn.stu.mvp.decision;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1 giờ 10 sáng (giờ Việt Nam) và mỗi lần khởi động: áp dụng quyết định đã duyệt tới ngày hiệu lực. */
@Component
public class DecisionJob {

    private static final Logger log = LoggerFactory.getLogger(DecisionJob.class);

    private final DecisionService service;

    public DecisionJob(DecisionService service) {
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    @Scheduled(cron = "0 10 1 * * *", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        int applied = service.runDaily();
        if (applied > 0) log.info("Quyết định nhân sự: áp dụng {} quyết định tới ngày hiệu lực", applied);
    }
}
