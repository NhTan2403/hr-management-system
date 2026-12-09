package vn.stu.mvp.reward;

import jakarta.persistence.criteria.Predicate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.payroll.PayrollPeriodRepository;
import vn.stu.mvp.payroll.PayrollStatus;
import vn.stu.mvp.reward.RewardDtos.RewardRequest;
import vn.stu.mvp.reward.RewardDtos.RewardResponse;
import vn.stu.mvp.reward.RewardDtos.Summary;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Khen thưởng & vi phạm (DESIGN_V3 – M8). Khoản có tiền đưa vào kỳ lương của tháng ghi ở payrollMonth:
 * thưởng cộng vào thu nhập (tính thuế); vi phạm là khoản bồi thường thiệt hại khấu trừ vào lương sau thuế
 * (kỳ lương giới hạn tối đa 30%). Không thêm / sửa / xóa khoản thuộc tháng lương đã chốt.
 */
@Service
public class RewardService {

    private static final Set<String> SORTABLE = Set.of("id", "decisionDate", "amount", "payrollMonth", "createdAt");

    public record Filter(RewardKind kind, String payrollMonth, String keyword, Long departmentId, Long userId) {
    }

    private final RewardDisciplineRepository repository;
    private final UserRepository users;
    private final PayrollPeriodRepository periods;
    private final DepartmentService departments;

    public RewardService(RewardDisciplineRepository repository, UserRepository users, PayrollPeriodRepository periods,
                         DepartmentService departments) {
        this.repository = repository;
        this.users = users;
        this.periods = periods;
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public PageResponse<RewardResponse> findAll(Filter f, Pageable pageable) {
        Set<String> locked = lockedMonths();
        return PageResponse.from(repository.findAll(spec(f), Sorts.only(pageable, SORTABLE))
                .map(r -> RewardResponse.from(r, isLocked(r, locked))));
    }

    @Transactional(readOnly = true)
    public Summary summary(Filter f) {
        long rc = 0, ra = 0, dc = 0, da = 0;
        for (RewardDiscipline r : repository.findAll(spec(f))) {
            if (r.getKind() == RewardKind.REWARD) { rc++; ra += r.getAmount(); } else { dc++; da += r.getAmount(); }
        }
        return new Summary(rc, ra, dc, da);
    }

    @Transactional(readOnly = true)
    public RewardResponse findById(Long id) {
        RewardDiscipline r = get(id);
        return RewardResponse.from(r, isLocked(r, lockedMonths()));
    }

    @Transactional(readOnly = true)
    public List<RewardResponse> mine(Long userId) {
        Set<String> locked = lockedMonths();
        return repository.findByUserIdOrderByDecisionDateDescIdDesc(userId).stream()
                .map(r -> RewardResponse.from(r, isLocked(r, locked))).toList();
    }

    @Transactional
    public RewardResponse create(RewardRequest req, Long callerId) {
        RewardDiscipline r = new RewardDiscipline();
        r.setCreatedBy(users.getReferenceById(callerId));
        apply(r, req);
        return RewardResponse.from(repository.save(r), false);
    }

    @Transactional
    public RewardResponse update(Long id, RewardRequest req) {
        RewardDiscipline r = get(id);
        checkNotLocked(r.getPayrollMonth(), "sửa");
        apply(r, req);
        return RewardResponse.from(repository.saveAndFlush(r), false);
    }

    @Transactional
    public void delete(Long id) {
        RewardDiscipline r = get(id);
        checkNotLocked(r.getPayrollMonth(), "xóa");
        repository.delete(r);
    }

    private void apply(RewardDiscipline r, RewardRequest req) {
        User user = users.findById(req.userId()).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + req.userId()));
        boolean sameUser = r.getUser() != null && r.getUser().getId().equals(user.getId());
        if (user.getStatus() == EmployeeStatus.RESIGNED && !sameUser) {
            throw new BadRequestException(user.getName() + " đã nghỉ việc, không ghi khen thưởng / vi phạm mới được");
        }
        if (req.decisionDate().isAfter(ContractService.today())) {
            throw new BadRequestException("Ngày quyết định không được sau hôm nay");
        }
        String month = Texts.trimToNull(req.payrollMonth());
        if (req.amount() > 0 && month == null) {
            throw new BadRequestException("Khoản có tiền phải chọn tháng đưa vào lương");
        }
        if (req.amount() == 0) month = null;
        if (month != null) {
            YearMonth m = YearMonth.parse(month);
            if (m.isBefore(YearMonth.from(req.decisionDate()))) {
                throw new BadRequestException("Tháng đưa vào lương không được trước tháng của ngày quyết định");
            }
            checkNotLocked(month, "đưa thêm khoản tiền vào");
        }
        r.setUser(user);
        r.setKind(req.kind());
        r.setTitle(req.title().trim());
        r.setDecisionDate(req.decisionDate());
        r.setAmount(req.amount());
        r.setPayrollMonth(month);
        r.setDescription(Texts.trimToNull(req.description()));
    }

    private void checkNotLocked(String month, String action) {
        if (month == null) return;
        YearMonth m = YearMonth.parse(month);
        periods.findByYearAndMonth(m.getYear(), m.getMonthValue())
                .filter(p -> p.getStatus() == PayrollStatus.LOCKED)
                .ifPresent(p -> {
                    throw new BadRequestException("Kỳ lương tháng " + m.getMonthValue() + "/" + m.getYear()
                            + " đã chốt, không " + action + " được; hãy chọn tháng lương sau");
                });
    }

    private Set<String> lockedMonths() {
        Set<String> set = new HashSet<>();
        periods.findAll().stream().filter(p -> p.getStatus() == PayrollStatus.LOCKED)
                .forEach(p -> set.add(p.yearMonth().toString()));
        return set;
    }

    private static boolean isLocked(RewardDiscipline r, Set<String> locked) {
        return r.getPayrollMonth() != null && locked.contains(r.getPayrollMonth());
    }

    private Specification<RewardDiscipline> spec(Filter f) {
        Set<Long> deptIds = f.departmentId() == null ? null : departments.withDescendants(Set.of(f.departmentId()));
        String kw = Texts.likePattern(f.keyword());
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            if (f.kind() != null) and.add(cb.equal(root.get("kind"), f.kind()));
            if (Texts.trimToNull(f.payrollMonth()) != null) and.add(cb.equal(root.get("payrollMonth"), f.payrollMonth().trim()));
            if (f.userId() != null) and.add(cb.equal(user.get("id"), f.userId()));
            and.add(cb.or(cb.like(cb.lower(user.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!'),
                    cb.like(cb.lower(root.get("title")), kw, '!')));
            if (deptIds != null) and.add(user.get("department").get("id").in(deptIds));
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private RewardDiscipline get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy khen thưởng / vi phạm có id " + id));
    }
}
