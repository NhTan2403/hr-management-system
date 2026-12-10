package vn.stu.mvp.seed;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.reward.RewardDiscipline;
import vn.stu.mvp.reward.RewardDisciplineRepository;
import vn.stu.mvp.reward.RewardKind;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Khen thưởng / vi phạm mẫu: thưởng và khoản bồi thường đưa vào lương tháng trước (vào kỳ lương mẫu đã chốt),
 * thưởng cho tháng này (kỳ chưa lập), và khen thưởng / nhắc nhở không có tiền. Chạy trước kỳ lương mẫu.
 * Chỉ thêm khi bảng còn trống.
 */
@Component
public class SampleRewardSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleRewardSeeder.class);

    private final RewardDisciplineRepository rewards;
    private final UserRepository users;

    public SampleRewardSeeder(RewardDisciplineRepository rewards, UserRepository users) {
        this.rewards = rewards;
        this.users = users;
    }

    @Transactional
    public void seed() {
        Map<String, User> p = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith("@saomai.vn") && u.getEmployeeCode() != null)
                .forEach(u -> p.put(u.getEmployeeCode(), u));
        if (p.isEmpty()) return;
        // Chỉ xét khen thưởng / vi phạm của nhân sự mẫu
        if (p.values().stream().anyMatch(u -> !rewards.findByUserIdOrderByDecisionDateDescIdDesc(u.getId()).isEmpty())) return;
        User hr = p.get("NV002");
        LocalDate today = ContractService.today();
        YearMonth last = YearMonth.from(today).minusMonths(1);
        YearMonth now = YearMonth.from(today);
        LocalDate lastDay = last.atDay(20);
        List<RewardDiscipline> list = new ArrayList<>();
        add(list, p.get("NV019"), RewardKind.REWARD, "Hoàn thành sớm dự án cổng thanh toán", lastDay, 3_000_000, last, "Bàn giao trước hạn 2 tuần, khách hàng đánh giá cao", hr);
        add(list, p.get("NV014"), RewardKind.REWARD, "Đạt 130% chỉ tiêu doanh số tháng", lastDay, 2_000_000, last, null, hr);
        add(list, p.get("NV023"), RewardKind.REWARD, "Phát hiện lỗi nghiêm trọng trước khi phát hành", lastDay, 1_500_000, last, null, hr);
        add(list, p.get("NV008"), RewardKind.DISCIPLINE, "Làm hỏng máy chiếu phòng họp tầng 3", lastDay.minusDays(5), 500_000, last,
                "Bồi thường một phần chi phí sửa chữa theo biên bản ngày " + lastDay.minusDays(5), hr);
        add(list, p.get("NV026"), RewardKind.DISCIPLINE, "Đi trễ nhiều lần không lý do", lastDay.plusDays(3), 0, null, "Nhắc nhở bằng văn bản lần 1", hr);
        add(list, p.get("NV007"), RewardKind.REWARD, "Giấy khen nhân viên tận tâm năm", today.minusDays(3), 0, null, null, hr);
        add(list, p.get("NV020"), RewardKind.REWARD, "Thưởng sáng kiến tự động hóa kiểm thử", today.minusDays(2), 1_000_000, now, null, hr);
        rewards.saveAll(list);
        log.info("Đã thêm {} khen thưởng / vi phạm mẫu", list.size());
    }

    private static void add(List<RewardDiscipline> list, User u, RewardKind kind, String title, LocalDate date, long amount,
                            YearMonth month, String description, User by) {
        if (u == null) return;
        RewardDiscipline r = new RewardDiscipline();
        r.setUser(u);
        r.setKind(kind);
        r.setTitle(title);
        r.setDecisionDate(date);
        r.setAmount(amount);
        r.setPayrollMonth(month == null ? null : month.toString());
        r.setDescription(description);
        r.setCreatedBy(by);
        list.add(r);
    }
}
