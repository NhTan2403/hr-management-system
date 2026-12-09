package vn.stu.mvp.leave;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.WorkCalendar;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.leave.LeaveDtos.BalanceResponse;
import vn.stu.mvp.leave.LeaveDtos.BalanceUpdateRequest;
import vn.stu.mvp.leave.LeaveDtos.Person;
import vn.stu.mvp.leave.LeaveRequest.Status;
import vn.stu.mvp.leave.LeaveRequest.Type;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Quỹ phép năm (DESIGN_V3 – M6). Tạo tự động đầu năm và khi nhân viên mới vào làm (job hằng ngày),
 * hoặc ngay khi cần (xem phép, gửi đơn). Số đã dùng luôn tính lại từ đơn phép năm đã duyệt.
 */
@Service
public class LeaveBalanceService {

    private static final Set<String> SORTABLE = Set.of("id", "entitledDays", "usedDays");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(1);

    private final LeaveBalanceRepository repository;
    private final LeaveRequestRepository leaves;
    private final UserRepository users;
    private final WorkCalendar calendar;
    private final DepartmentService departments;

    public LeaveBalanceService(LeaveBalanceRepository repository, LeaveRequestRepository leaves, UserRepository users,
                               WorkCalendar calendar, DepartmentService departments) {
        this.repository = repository;
        this.leaves = leaves;
        this.users = users;
        this.calendar = calendar;
        this.departments = departments;
    }

    /** Số ngày làm việc của đơn rơi vào năm year (đơn vắt qua năm mới chỉ tính phần thuộc năm đó). */
    BigDecimal daysInYear(LeaveRequest l, int year) {
        if (l.getStartDate().getYear() == year && l.getEndDate().getYear() == year && l.getWorkingDays() != null) {
            return l.getWorkingDays();
        }
        LocalDate from = max(l.getStartDate(), LocalDate.of(year, 1, 1));
        LocalDate to = min(l.getEndDate(), LocalDate.of(year, 12, 31));
        if (from.isAfter(to)) return ZERO;
        return BigDecimal.valueOf(calendar.workingDays(from, to)).setScale(1);
    }

    /** Tổng ngày phép năm của các đơn có trạng thái cho trước, thuộc năm year. */
    BigDecimal annualDays(Long userId, int year, Set<Status> statuses) {
        return leaves.findInRange(userId, Type.ANNUAL, statuses, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
                .stream().map(l -> daysInYear(l, year)).reduce(ZERO, BigDecimal::add);
    }

    /** Lấy quỹ phép, chưa có thì tạo theo chính sách. Rỗng = người này không có phép năm trong năm đó. */
    @Transactional
    public Optional<LeaveBalance> ensure(User user, int year) {
        Optional<LeaveBalance> found = repository.findByUserIdAndYear(user.getId(), year);
        if (found.isPresent()) return found;
        return LeavePolicy.entitlement(user, year).map(days -> {
            LeaveBalance b = new LeaveBalance();
            b.setUser(user);
            b.setYear(year);
            b.setEntitledDays(days);
            b.setUsedDays(annualDays(user.getId(), year, EnumSet.of(Status.APPROVED)));
            return repository.save(b);
        });
    }

    /** Tạo quỹ phép năm cho mọi nhân viên đang làm chưa có. Trả về số quỹ vừa tạo. */
    @Transactional
    public int ensureAll(int year) {
        Set<Long> has = new HashSet<>(repository.userIdsWithBalance(year));
        int created = 0;
        for (User u : users.findByStatusNot(EmployeeStatus.RESIGNED)) {
            // Tài khoản hệ thống (không mã nhân viên, không phòng ban) không có quỹ phép
            if (u.getEmployeeCode() == null && u.getDepartment() == null) continue;
            if (!has.contains(u.getId()) && ensure(u, year).isPresent()) created++;
        }
        return created;
    }

    /** Xóa quỹ phép tạo nhầm cho tài khoản hệ thống (xem LeaveBalanceRepository). */
    @Transactional
    public int cleanSystemAccounts() {
        return repository.deleteUnusedOfSystemAccounts();
    }

    /** Tính lại số ngày đã dùng sau khi duyệt đơn phép năm. */
    @Transactional
    public void recomputeUsed(User user, int year) {
        ensure(user, year).ifPresent(b -> b.setUsedDays(annualDays(user.getId(), year, EnumSet.of(Status.APPROVED))));
    }

    @Transactional
    public BalanceResponse mine(Long userId, Integer year) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
        int y = year == null ? ContractService.today().getYear() : year;
        return ensure(user, y).map(this::view).orElseGet(() -> new BalanceResponse(null, Person.of(user), y, false,
                ZERO, ZERO, ZERO, ZERO, ZERO, ZERO));
    }

    @Transactional
    public PageResponse<BalanceResponse> findAll(Integer year, String keyword, Long departmentId, Pageable pageable) {
        int y = year == null ? ContractService.today().getYear() : year;
        if (y == ContractService.today().getYear()) ensureAll(y);
        Set<Long> deptIds = departmentId == null ? null : departments.withDescendants(Set.of(departmentId));
        String kw = Texts.likePattern(keyword);
        Specification<LeaveBalance> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            and.add(cb.equal(root.get("year"), y));
            and.add(cb.or(cb.like(cb.lower(user.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!')));
            if (deptIds != null) and.add(user.get("department").get("id").in(deptIds));
            return cb.and(and.toArray(Predicate[]::new));
        };
        return PageResponse.from(repository.findAll(spec, Sorts.only(pageable, SORTABLE)).map(this::view));
    }

    @Transactional
    public BalanceResponse update(Long id, BalanceUpdateRequest request, Long callerId) {
        LeaveBalance b = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy quỹ phép có id " + id));
        if (b.getUser().getId().equals(callerId)) {
            throw new BadRequestException("Không tự sửa số ngày phép của chính mình; hãy nhờ người khác trong Phòng nhân sự");
        }
        BigDecimal days = request.entitledDays();
        if (days.multiply(BigDecimal.valueOf(2)).stripTrailingZeros().scale() > 0) {
            throw new BadRequestException("Số ngày phép phải là số nguyên hoặc lẻ nửa ngày (ví dụ 12 hoặc 12,5)");
        }
        BigDecimal committed = b.getUsedDays().add(annualDays(b.getUser().getId(), b.getYear(), EnumSet.of(Status.PENDING)));
        if (days.compareTo(committed) < 0) {
            throw new BadRequestException("Số ngày được cấp không được nhỏ hơn số ngày đã dùng và đang chờ duyệt ("
                    + committed.stripTrailingZeros().toPlainString() + " ngày)");
        }
        b.setEntitledDays(days.setScale(1));
        return view(repository.saveAndFlush(b));
    }

    BalanceResponse view(LeaveBalance b) {
        BigDecimal pending = annualDays(b.getUser().getId(), b.getYear(), EnumSet.of(Status.PENDING));
        BigDecimal remaining = b.remaining();
        BigDecimal def = LeavePolicy.entitlement(b.getUser(), b.getYear()).orElse(ZERO);
        return new BalanceResponse(b.getId(), Person.of(b.getUser()), b.getYear(), true, b.getEntitledDays(),
                b.getUsedDays(), pending, remaining, remaining.subtract(pending), def);
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
