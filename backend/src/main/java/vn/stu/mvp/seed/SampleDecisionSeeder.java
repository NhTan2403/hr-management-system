package vn.stu.mvp.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.contract.Contract;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.contract.ContractStatus;
import vn.stu.mvp.decision.CareerDecision;
import vn.stu.mvp.decision.CareerDecisionRepository;
import vn.stu.mvp.decision.DecisionStatus;
import vn.stu.mvp.decision.DecisionType;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Quyết định nhân sự mẫu cho công ty mẫu: đã áp dụng (hồ sơ đổi lương theo), đã duyệt chờ hiệu lực, đang chờ duyệt
 * (Trưởng phòng đề xuất, nhân viên tự đề xuất), bị từ chối. Ngày tính theo lúc khởi tạo, sau ngày bắt đầu hợp đồng
 * đang hiệu lực, lương trong khung của vị trí. Chỉ thêm khi bảng quyết định còn trống.
 */
@Component
public class SampleDecisionSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleDecisionSeeder.class);
    private static final String EMAIL_DOMAIN = "@saomai.vn";

    private final CareerDecisionRepository decisions;
    private final UserRepository users;
    private final ContractRepository contracts;
    private final DepartmentRepository departments;
    private final PositionRepository positions;
    /** Số quyết định cuối đã cấp theo tiền tố năm (QD2026-): nối tiếp số đang có, không trùng số thật. */
    private final Map<String, Integer> numbers = new HashMap<>();

    public SampleDecisionSeeder(CareerDecisionRepository decisions, UserRepository users, ContractRepository contracts,
                                DepartmentRepository departments, PositionRepository positions) {
        this.decisions = decisions;
        this.users = users;
        this.contracts = contracts;
        this.departments = departments;
        this.positions = positions;
    }

    @Transactional
    public void seed() {
        Map<String, User> p = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith(EMAIL_DOMAIN) && u.getEmployeeCode() != null)
                .forEach(u -> p.put(u.getEmployeeCode(), u));
        if (p.isEmpty()) return;
        // Chỉ xét quyết định của nhân sự mẫu
        if (p.values().stream().anyMatch(u -> !decisions.findByUserIdOrderByEffectiveDateDescIdDesc(u.getId()).isEmpty())) return;
        LocalDate today = ContractService.today();
        Map<String, Department> dept = new HashMap<>();
        departments.findAll().forEach(d -> dept.put(d.getCode(), d));
        Map<String, Position> pos = new HashMap<>();
        positions.findAll().forEach(x -> pos.put(x.getCode(), x));
        numbers.clear();
        int n = 0;

        // Đã áp dụng: tăng lương giữa kỳ hợp đồng (hồ sơ đổi lương theo quyết định)
        n += applied(p.get("NV019"), DecisionType.SALARY_INCREASE, null, null, 2_000_000, today.minusDays(60),
                "Hoàn thành xuất sắc dự án cổng thanh toán", p.get("NV018"), p.get("NV003"));
        n += applied(p.get("NV014"), DecisionType.SALARY_INCREASE, null, null, 1_500_000, today.minusDays(40),
                "Vượt chỉ tiêu doanh số quý 3", p.get("NV013"), p.get("NV002"));
        // Đã duyệt, chờ ngày hiệu lực (đầu tháng sau)
        LocalDate nextMonth = today.withDayOfMonth(1).plusMonths(1);
        n += approved(p.get("NV023"), DecisionType.APPOINTMENT, null, pos.get("TN"), 21_000_000L, nextMonth,
                "Bổ nhiệm trưởng nhóm kiểm thử tự động", p.get("NV022"), p.get("NV002"));
        // Chờ duyệt: Trưởng phòng đề xuất, nhân viên tự đề xuất
        n += pending(p.get("NV008"), DecisionType.SALARY_INCREASE, null, null, 11_500_000L, nextMonth,
                "Hoàn thành tốt quyết toán thuế năm", p.get("NV006"));
        n += pending(p.get("NV020"), DecisionType.SALARY_INCREASE, null, null, 18_000_000L, nextMonth,
                "Đánh giá năng lực cuối năm đạt loại giỏi", p.get("NV018"));
        n += pending(p.get("NV026"), DecisionType.TRANSFER, dept.get("KD-HCM"), pos.get("NVKD"), null, nextMonth.plusMonths(1),
                "Mong muốn chuyển sang mảng kinh doanh để phát triển kỹ năng bán hàng", p.get("NV026"));
        // Bị từ chối
        CareerDecision rejected = build(p.get("NV011"), DecisionType.APPOINTMENT, null, pos.get("TN"), 20_000_000L,
                today.minusDays(20), "Đề xuất làm trưởng nhóm kinh doanh Hà Nội", p.get("NV010"));
        if (rejected != null) {
            rejected.setStatus(DecisionStatus.REJECTED);
            rejected.setReviewedBy(p.get("NV002"));
            rejected.setReviewedAt(at(today.minusDays(25)));
            rejected.setReviewNote("Nhóm Hà Nội đã có trưởng nhóm; xem xét lại sau 6 tháng");
            decisions.save(rejected);
            n++;
        }
        log.info("Đã thêm {} quyết định nhân sự mẫu", n);
    }

    private int applied(User u, DecisionType type, Department d, Position x, long raise, LocalDate eff, String reason,
                        User proposer, User reviewer) {
        CareerDecision c = build(u, type, d, x, u == null || u.getBaseSalary() == null ? null : u.getBaseSalary() + raise,
                eff, reason, proposer);
        if (c == null || !c.targetPositionAccepts()) return 0;
        c.setStatus(DecisionStatus.APPLIED);
        review(c, reviewer, eff.minusDays(7));
        c.setAppliedAt(at(eff));
        u.setBaseSalary(c.getNewSalary());
        decisions.save(c);
        return 1;
    }

    private int approved(User u, DecisionType type, Department d, Position x, Long salary, LocalDate eff, String reason,
                         User proposer, User reviewer) {
        CareerDecision c = build(u, type, d, x, salary, eff, reason, proposer);
        if (c == null || !c.targetPositionAccepts()) return 0;
        c.setStatus(DecisionStatus.APPROVED);
        review(c, reviewer, ContractService.today().minusDays(2));
        decisions.save(c);
        return 1;
    }

    private int pending(User u, DecisionType type, Department d, Position x, Long salary, LocalDate eff, String reason, User proposer) {
        CareerDecision c = build(u, type, d, x, salary, eff, reason, proposer);
        if (c == null || !c.targetPositionAccepts()) return 0;
        decisions.save(c);
        return 1;
    }

    /** Null nếu thiếu người hoặc ngày hiệu lực trước hợp đồng đang hiệu lực (giữ lịch sử lương đúng thứ tự). */
    private CareerDecision build(User u, DecisionType type, Department d, Position x, Long salary, LocalDate eff,
                                 String reason, User proposer) {
        if (u == null || proposer == null || u.getStatus() != EmployeeStatus.ACTIVE) return null;
        List<Contract> active = contracts.findByUserIdAndStatusInOrderByStartDateDesc(u.getId(), List.of(ContractStatus.ACTIVE));
        if (!active.isEmpty() && !eff.isAfter(active.get(0).getStartDate())) return null;
        CareerDecision c = new CareerDecision();
        c.setUser(u);
        c.setType(type);
        c.setOldDepartment(u.getDepartment());
        c.setOldPosition(u.getPosition());
        c.setOldSalary(u.getBaseSalary());
        c.setNewDepartment(d);
        c.setNewPosition(x);
        c.setNewSalary(salary);
        c.setEffectiveDate(eff);
        c.setReason(reason);
        c.setProposedBy(proposer);
        return c;
    }

    private void review(CareerDecision c, User reviewer, LocalDate day) {
        String prefix = "QD" + day.getYear() + "-";
        int n = numbers.computeIfAbsent(prefix, x -> decisions.maxNumber(prefix + "%")
                .map(s -> Integer.parseInt(s.substring(prefix.length()))).orElse(0));
        String no;
        do {
            no = prefix + String.format("%04d", ++n);
        } while (decisions.existsByDecisionNo(no));
        numbers.put(prefix, n);
        c.setDecisionNo(no);
        c.setReviewedBy(reviewer);
        c.setReviewedAt(at(day));
        c.setReviewNote("Đồng ý");
    }

    private static Instant at(LocalDate day) {
        return day.atTime(9, 0).atZone(ContractService.ZONE).toInstant();
    }
}
