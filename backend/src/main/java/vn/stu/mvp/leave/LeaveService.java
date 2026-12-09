package vn.stu.mvp.leave;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.WorkCalendar;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.ForbiddenException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.leave.LeaveDtos.DaysPreview;
import vn.stu.mvp.leave.LeaveDtos.LeaveCreateRequest;
import vn.stu.mvp.leave.LeaveDtos.LeaveResponse;
import vn.stu.mvp.leave.LeaveDtos.MySummary;
import vn.stu.mvp.leave.LeaveDtos.TeamLeave;
import vn.stu.mvp.leave.LeaveRequest.Status;
import vn.stu.mvp.leave.LeaveRequest.Type;
import vn.stu.mvp.security.DataScope;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Đơn nghỉ (DESIGN_V3 – M6). Nhân viên gửi / rút đơn của mình; Trưởng phòng duyệt đơn của nhân viên phòng mình
 * (kể cả phòng con, và người nhận mình là quản lý trực tiếp); Phòng nhân sự duyệt mọi đơn.
 * Số ngày của đơn chỉ tính ngày làm việc; đơn phép năm không vượt số ngày phép còn lại; duyệt thì trừ quỹ phép.
 */
@Service
public class LeaveService {

    private static final Set<String> SORTABLE = Set.of("id", "startDate", "endDate", "status", "type", "createdAt");
    /** Một đơn tối đa 30 ngày theo lịch; nghỉ dài hơn thì làm việc trực tiếp với Phòng nhân sự. */
    static final long MAX_DAYS = 30;

    public record Filter(Status status, Type type, String keyword, Long departmentId, LocalDate from, LocalDate to) {
    }

    private final LeaveRequestRepository repository;
    private final UserRepository users;
    private final WorkCalendar calendar;
    private final LeaveBalanceService balances;
    private final DataScope scope;
    private final DepartmentService departments;

    public LeaveService(LeaveRequestRepository repository, UserRepository users, WorkCalendar calendar,
                        LeaveBalanceService balances, DataScope scope, DepartmentService departments) {
        this.repository = repository;
        this.users = users;
        this.calendar = calendar;
        this.balances = balances;
        this.scope = scope;
        this.departments = departments;
    }

    // ----- Phía nhân viên: chỉ thấy và thao tác trên đơn của mình -----

    @Transactional(readOnly = true)
    public PageResponse<LeaveResponse> mine(Long userId, Pageable pageable) {
        return PageResponse.from(repository.findByUserId(userId, Sorts.only(pageable, SORTABLE)).map(LeaveResponse::from));
    }

    @Transactional(readOnly = true)
    public MySummary mySummary(Long userId) {
        return new MySummary(repository.countByUserIdAndStatus(userId, Status.PENDING),
                repository.countByUserIdAndStatus(userId, Status.APPROVED),
                repository.countByUserIdAndStatus(userId, Status.REJECTED));
    }

    /** Xem trước số ngày làm việc và các ngày lễ trong khoảng, để form gửi đơn hiển thị. */
    @Transactional(readOnly = true)
    public DaysPreview preview(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start) || ChronoUnit.DAYS.between(start, end) > 366) {
            throw new BadRequestException("Khoảng ngày không hợp lệ");
        }
        return new DaysPreview(calendar.workingDays(start, end), calendar.holidays(start, end));
    }

    @Transactional
    public LeaveResponse create(Long userId, LeaveCreateRequest request) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        if (end.isBefore(start)) {
            throw new BadRequestException("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu");
        }
        if (start.isBefore(ContractService.today())) {
            throw new BadRequestException("Không thể xin nghỉ cho ngày đã qua");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS) {
            throw new BadRequestException("Mỗi đơn chỉ xin nghỉ tối đa " + MAX_DAYS + " ngày");
        }
        Map<Integer, Integer> byYear = calendar.byYear(start, end);
        int working = byYear.values().stream().mapToInt(Integer::intValue).sum();
        if (working == 0) {
            throw new BadRequestException("Khoảng ngày bạn chọn rơi vào thứ Bảy, Chủ nhật hoặc ngày lễ, không cần xin nghỉ");
        }
        if (repository.overlaps(userId, start, end)) {
            throw new ConflictException("Bạn đã có đơn nghỉ trùng khoảng ngày này");
        }
        if (request.type() == Type.ANNUAL) {
            for (var e : byYear.entrySet()) checkAvailable(user, e.getKey(), BigDecimal.valueOf(e.getValue()), true);
        }
        LeaveRequest leave = new LeaveRequest();
        leave.setUser(user);
        leave.setType(request.type());
        leave.setStartDate(start);
        leave.setEndDate(end);
        leave.setWorkingDays(BigDecimal.valueOf(working).setScale(1));
        leave.setReason(request.reason().trim());
        return LeaveResponse.from(repository.save(leave));
    }

    /**
     * Còn đủ phép năm không. Khi gửi đơn (includePending) trừ cả các đơn phép năm đang chờ duyệt để không
     * gửi chồng nhiều đơn vượt quỹ; khi duyệt chỉ so với số đã dùng.
     */
    private void checkAvailable(User user, int year, BigDecimal need, boolean includePending) {
        Optional<LeaveBalance> balance = balances.ensure(user, year);
        if (balance.isEmpty()) {
            throw new BadRequestException(user.getName() + " không có phép năm " + year
                    + " (thực tập sinh hoặc chưa vào làm). Hãy chọn nghỉ không lương");
        }
        BigDecimal left = balance.get().remaining();
        BigDecimal pending = includePending ? balances.annualDays(user.getId(), year, EnumSet.of(Status.PENDING)) : BigDecimal.ZERO;
        BigDecimal available = left.subtract(pending);
        if (need.compareTo(available) > 0) {
            String extra = pending.signum() > 0 ? " (đã trừ " + plain(pending) + " ngày đang chờ duyệt)" : "";
            throw new BadRequestException("Phép năm " + year + " chỉ còn " + plain(available.max(BigDecimal.ZERO)) + " ngày"
                    + extra + ", đơn này cần " + plain(need) + " ngày. Hãy rút ngắn đơn hoặc chọn nghỉ không lương");
        }
    }

    /** Rút lại đơn của chính mình khi đơn còn chờ duyệt. */
    @Transactional
    public void cancel(Long userId, Long id) {
        LeaveRequest leave = get(id);
        // Đơn của người khác cũng báo "không tìm thấy" để không lộ việc đơn đó tồn tại
        if (!leave.getUser().getId().equals(userId)) {
            throw new NotFoundException("Không tìm thấy đơn nghỉ có id " + id);
        }
        if (leave.getStatus() != Status.PENDING) {
            throw new BadRequestException("Chỉ rút được đơn đang chờ duyệt");
        }
        repository.delete(leave);
    }

    /** Lịch nghỉ của phòng mình (đơn đã duyệt của đồng nghiệp cùng phòng trong tháng), không có lý do nghỉ. */
    @Transactional(readOnly = true)
    public List<TeamLeave> teamCalendar(Long userId, YearMonth month) {
        User me = users.findById(userId).orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
        List<Long> ids = me.getDepartment() == null ? List.of(userId)
                : users.findByDepartmentIdAndStatusNot(me.getDepartment().getId(), EmployeeStatus.RESIGNED).stream()
                        .map(User::getId).toList();
        return repository.findApproved(ids, month.atDay(1), month.atEndOfMonth()).stream()
                .sorted(java.util.Comparator.comparing(LeaveRequest::getStartDate))
                .map(TeamLeave::from).toList();
    }

    // ----- Phía người duyệt: Phòng nhân sự xem tất cả, Trưởng phòng xem phòng mình -----

    @Transactional(readOnly = true)
    public PageResponse<LeaveResponse> findAll(Filter filter, Long callerId, Pageable pageable) {
        return PageResponse.from(repository.findAll(spec(filter, callerId), Sorts.only(pageable, SORTABLE))
                .map(LeaveResponse::from));
    }

    /** Lịch nghỉ cho người duyệt: đơn chờ duyệt và đã duyệt có ngày trong tháng. */
    @Transactional(readOnly = true)
    public List<LeaveResponse> calendar(YearMonth month, Long departmentId, Long callerId) {
        Filter f = new Filter(null, null, null, departmentId, month.atDay(1), month.atEndOfMonth());
        Specification<LeaveRequest> notRejected = (root, q, cb) -> cb.notEqual(root.get("status"), Status.REJECTED);
        return repository.findAll(spec(f, callerId).and(notRejected), Sort.by("startDate")).stream()
                .map(LeaveResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public long pendingCount(Long callerId) {
        return repository.count(spec(new Filter(Status.PENDING, null, null, null, null, null), callerId));
    }

    @Transactional(readOnly = true)
    public LeaveResponse findById(Long id, Long callerId) {
        LeaveRequest leave = get(id);
        if (!scope.canSee(callerId, leave.getUser())) {
            throw new ForbiddenException("Bạn chỉ xem được đơn nghỉ của nhân viên phòng mình");
        }
        return LeaveResponse.from(leave);
    }

    @Transactional
    public LeaveResponse review(Long id, Long reviewerId, boolean approve, String note) {
        LeaveRequest leave = get(id);
        if (leave.getUser().getId().equals(reviewerId)) {
            throw new BadRequestException("Không thể tự duyệt đơn của chính mình");
        }
        if (!scope.canSee(reviewerId, leave.getUser())) {
            throw new ForbiddenException("Bạn chỉ duyệt được đơn nghỉ của nhân viên phòng mình");
        }
        if (leave.getStatus() != Status.PENDING) {
            throw new BadRequestException("Đơn này đã được xử lý");
        }
        if (approve && leave.getType() == Type.ANNUAL) {
            for (var e : calendar.byYear(leave.getStartDate(), leave.getEndDate()).entrySet()) {
                checkAvailable(leave.getUser(), e.getKey(), BigDecimal.valueOf(e.getValue()), false);
            }
        }
        if (!approve && Texts.trimToNull(note) == null) {
            throw new BadRequestException("Vui lòng nhập lý do từ chối để nhân viên biết");
        }
        leave.setStatus(approve ? Status.APPROVED : Status.REJECTED);
        leave.setReviewNote(Texts.trimToNull(note));
        leave.setReviewedBy(users.getReferenceById(reviewerId));
        leave.setReviewedAt(Instant.now());
        repository.flush();
        if (approve && leave.getType() == Type.ANNUAL) {
            for (int y = leave.getStartDate().getYear(); y <= leave.getEndDate().getYear(); y++) {
                balances.recomputeUsed(leave.getUser(), y);
            }
        }
        return LeaveResponse.from(leave);
    }

    /** Nhân viên nghỉ việc: đơn còn chờ duyệt được tự động từ chối. */
    @Transactional
    public void rejectPendingOnResign(Long userId) {
        for (LeaveRequest l : repository.findByUserIdAndStatus(userId, Status.PENDING)) {
            l.setStatus(Status.REJECTED);
            l.setReviewNote("Tự động từ chối do nhân viên nghỉ việc");
            l.setReviewedAt(Instant.now());
        }
    }

    /** Đơn gửi trước bản có quỹ phép chưa có số ngày làm việc: tính bù (chạy lúc khởi động). */
    @Transactional
    public int backfillWorkingDays() {
        List<LeaveRequest> list = repository.findByWorkingDaysIsNull();
        for (LeaveRequest l : list) {
            l.setWorkingDays(BigDecimal.valueOf(calendar.workingDays(l.getStartDate(), l.getEndDate())).setScale(1));
        }
        return list.size();
    }

    private Specification<LeaveRequest> spec(Filter f, Long callerId) {
        Optional<Set<Long>> visible = scope.departmentIds(callerId);
        Set<Long> filterDepts = f.departmentId() == null ? null : departments.withDescendants(Set.of(f.departmentId()));
        String kw = Texts.likePattern(f.keyword());
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            if (f.status() != null) and.add(cb.equal(root.get("status"), f.status()));
            if (f.type() != null) and.add(cb.equal(root.get("type"), f.type()));
            if (f.from() != null) and.add(cb.greaterThanOrEqualTo(root.get("endDate"), f.from()));
            if (f.to() != null) and.add(cb.lessThanOrEqualTo(root.get("startDate"), f.to()));
            and.add(cb.or(cb.like(cb.lower(user.get("name")), kw, '!'), cb.like(cb.lower(user.get("email")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!')));
            if (filterDepts != null) and.add(user.get("department").get("id").in(filterDepts));
            if (visible.isPresent()) {
                Predicate inDept = visible.get().isEmpty() ? cb.disjunction() : user.get("department").get("id").in(visible.get());
                and.add(cb.or(inDept, cb.equal(user.get("manager").get("id"), callerId)));
                and.add(cb.notEqual(user.get("id"), callerId));
            }
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private LeaveRequest get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn nghỉ có id " + id));
    }

    private static String plain(BigDecimal d) {
        return d.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
