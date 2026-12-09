package vn.stu.mvp.decision;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.ForbiddenException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.contract.ContractStatus;
import vn.stu.mvp.decision.DecisionDtos.DecisionRequest;
import vn.stu.mvp.decision.DecisionDtos.DecisionResponse;
import vn.stu.mvp.decision.DecisionDtos.SalaryPoint;
import vn.stu.mvp.decision.DecisionDtos.Stats;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.security.DataScope;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Quyết định nhân sự (DESIGN_V3 – M4): bổ nhiệm, tăng lương, điều chuyển, giáng chức.
 * Chờ duyệt → Đã duyệt → Đã áp dụng (ngày hiệu lực ≤ hôm nay thì áp dụng ngay, còn lại job hằng ngày áp dụng);
 * Chờ duyệt → Từ chối. Áp dụng = chép phòng ban (kèm công ty), vị trí, lương mới vào hồ sơ.
 * Nhân viên đề xuất cho mình; Trưởng phòng đề xuất cho nhân viên phòng mình; Phòng nhân sự đề xuất cho mọi người và duyệt.
 */
@Service
public class DecisionService {

    private static final Set<String> SORTABLE = Set.of("id", "effectiveDate", "createdAt", "decisionNo", "status", "type");
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final String AUTO_CANCEL_NOTE = "Tự động hủy do nhân viên nghỉ việc";

    public record Filter(DecisionStatus status, DecisionType type, String keyword, Long departmentId, Long userId) {
    }

    private final CareerDecisionRepository repository;
    private final UserRepository users;
    private final DepartmentRepository departments;
    private final PositionRepository positions;
    private final DepartmentService departmentService;
    private final ContractRepository contracts;
    private final DataScope scope;

    public DecisionService(CareerDecisionRepository repository, UserRepository users, DepartmentRepository departments,
                           PositionRepository positions, DepartmentService departmentService, ContractRepository contracts,
                           DataScope scope) {
        this.repository = repository;
        this.users = users;
        this.departments = departments;
        this.positions = positions;
        this.departmentService = departmentService;
        this.contracts = contracts;
        this.scope = scope;
    }

    // ---------- Đọc ----------

    @Transactional(readOnly = true)
    public PageResponse<DecisionResponse> findAll(Filter f, Long callerId, Pageable pageable) {
        boolean full = scope.isFullScope(callerId);
        return PageResponse.from(repository.findAll(spec(f, callerId), Sorts.only(pageable, SORTABLE))
                .map(d -> view(d, callerId, full)));
    }

    @Transactional(readOnly = true)
    public DecisionResponse findById(Long id, Long callerId) {
        CareerDecision d = get(id);
        if (!scope.canSee(callerId, d.getUser())) throw new ForbiddenException("Bạn chỉ xem được quyết định của nhân viên phòng mình");
        return view(d, callerId, scope.isFullScope(callerId));
    }

    @Transactional(readOnly = true)
    public Stats stats(Long callerId) {
        return new Stats(count(DecisionStatus.PENDING, callerId), count(DecisionStatus.APPROVED, callerId),
                count(DecisionStatus.APPLIED, callerId), count(DecisionStatus.REJECTED, callerId));
    }

    private long count(DecisionStatus status, Long callerId) {
        return repository.count(spec(new Filter(status, null, null, null, null), callerId));
    }

    /** Quyết định về chính mình (mọi trạng thái), mới nhất trước. */
    @Transactional(readOnly = true)
    public List<DecisionResponse> mine(Long userId) {
        return repository.findByUserIdOrderByEffectiveDateDescIdDesc(userId).stream()
                .map(d -> DecisionResponse.from(d, true, true)).toList();
    }

    /** Lương theo thời gian: hợp đồng đã áp dụng và quyết định đã áp dụng có đổi lương. */
    @Transactional(readOnly = true)
    public List<SalaryPoint> salaryHistory(Long userId, Long callerId) {
        User user = user(userId);
        if (!userId.equals(callerId) && !scope.isFullScope(callerId)) {
            throw new ForbiddenException("Bạn không có quyền xem lương của nhân viên này");
        }
        List<SalaryPoint> points = new ArrayList<>();
        contracts.findByUserIdAndStatusInOrderByStartDateDesc(user.getId(),
                        List.of(ContractStatus.ACTIVE, ContractStatus.EXPIRED, ContractStatus.TERMINATED)).stream()
                .filter(c -> c.getAppliedAt() != null)
                .forEach(c -> points.add(new SalaryPoint(c.getStartDate(), c.getSalary(), "CONTRACT", "Hợp đồng " + c.getContractNo())));
        repository.findByUserIdOrderByEffectiveDateDescIdDesc(user.getId()).stream()
                .filter(d -> d.getStatus() == DecisionStatus.APPLIED && d.getNewSalary() != null)
                .forEach(d -> points.add(new SalaryPoint(d.getEffectiveDate(), d.getNewSalary(), "DECISION",
                        label(d.getType()) + (d.getDecisionNo() == null ? "" : " " + d.getDecisionNo()))));
        points.sort(Comparator.comparing(SalaryPoint::date));
        return points;
    }

    // ---------- Đề xuất ----------

    /** forSelf: nhân viên tự đề xuất (người được quyết định là chính người gọi). */
    @Transactional
    public DecisionResponse create(DecisionRequest r, Long callerId, boolean forSelf) {
        User proposer = user(callerId);
        Long targetId = forSelf ? callerId : r.userId();
        if (targetId == null) throw new BadRequestException("Vui lòng chọn nhân viên");
        User target = user(targetId);
        if (!forSelf && !scope.canSee(callerId, target)) {
            throw new ForbiddenException("Bạn chỉ đề xuất được cho nhân viên phòng mình");
        }
        if (target.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException(target.getName() + " đã nghỉ việc, không lập quyết định được");
        }
        if (repository.existsByUserIdAndTypeAndStatus(target.getId(), r.type(), DecisionStatus.PENDING)) {
            throw new ConflictException(target.getName() + " đã có một đề xuất " + label(r.type()).toLowerCase()
                    + " đang chờ duyệt; hãy chờ duyệt xong hoặc rút đề xuất đó");
        }
        CareerDecision d = new CareerDecision();
        d.setUser(target);
        d.setProposedBy(proposer);
        d.setType(r.type());
        d.setEffectiveDate(r.effectiveDate());
        d.setReason(r.reason().trim());
        snapshot(d, target);
        Department newDept = r.newDepartmentId() == null ? null : departments.findById(r.newDepartmentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phòng ban có id " + r.newDepartmentId()));
        Position newPos = r.newPositionId() == null ? null : positions.findById(r.newPositionId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vị trí có id " + r.newPositionId()));
        // Giá trị mới trùng giá trị hiện tại coi như không đổi
        d.setNewDepartment(newDept != null && !same(newDept, d.getOldDepartment()) ? newDept : null);
        d.setNewPosition(newPos != null && !same(newPos, d.getOldPosition()) ? newPos : null);
        d.setNewSalary(r.newSalary() != null && !r.newSalary().equals(d.getOldSalary()) ? r.newSalary() : null);
        validate(d, target);
        boolean full = scope.isFullScope(callerId);
        return view(repository.save(d), callerId, full);
    }

    /** Người lập rút đề xuất còn chờ duyệt. */
    @Transactional
    public void withdraw(Long id, Long callerId) {
        CareerDecision d = get(id);
        if (!d.getProposedBy().getId().equals(callerId)) throw new NotFoundException("Không tìm thấy đề xuất có id " + id);
        if (d.getStatus() != DecisionStatus.PENDING) throw new BadRequestException("Chỉ rút được đề xuất đang chờ duyệt");
        repository.delete(d);
    }

    // ---------- Duyệt ----------

    @Transactional
    public DecisionResponse approve(Long id, Long reviewerId, String note) {
        CareerDecision d = pendingForReview(id, reviewerId);
        if (d.getUser().getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException(d.getUser().getName() + " đã nghỉ việc, hãy từ chối đề xuất này");
        }
        // Hồ sơ có thể đã đổi từ lúc đề xuất (quyết định khác vừa áp dụng): kiểm tra lại theo giá trị hiện tại
        snapshot(d, d.getUser());
        validate(d, d.getUser());
        d.setStatus(DecisionStatus.APPROVED);
        d.setDecisionNo(nextNumber());
        d.setReviewedBy(users.getReferenceById(reviewerId));
        d.setReviewedAt(Instant.now());
        d.setReviewNote(Texts.trimToNull(note));
        if (!d.getEffectiveDate().isAfter(ContractService.today())) apply(d);
        return view(d, reviewerId, true);
    }

    @Transactional
    public DecisionResponse reject(Long id, Long reviewerId, String note) {
        CareerDecision d = pendingForReview(id, reviewerId);
        if (Texts.trimToNull(note) == null) throw new BadRequestException("Vui lòng nhập lý do từ chối");
        d.setStatus(DecisionStatus.REJECTED);
        d.setReviewedBy(users.getReferenceById(reviewerId));
        d.setReviewedAt(Instant.now());
        d.setReviewNote(note.trim());
        return view(d, reviewerId, true);
    }

    private CareerDecision pendingForReview(Long id, Long reviewerId) {
        CareerDecision d = get(id);
        if (d.getUser().getId().equals(reviewerId)) throw new BadRequestException("Không tự duyệt quyết định về chính mình");
        if (d.getStatus() != DecisionStatus.PENDING) throw new BadRequestException("Quyết định này đã được xử lý");
        return d;
    }

    // ---------- Áp dụng ----------

    /** Job hằng ngày: áp dụng các quyết định đã duyệt tới ngày hiệu lực. Trả về số quyết định đã áp dụng. */
    @Transactional
    public int runDaily() {
        List<CareerDecision> due = repository.findByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
                DecisionStatus.APPROVED, ContractService.today());
        due.forEach(this::apply);
        return due.size();
    }

    private void apply(CareerDecision d) {
        User u = d.getUser();
        if (d.getNewDepartment() != null) {
            Department from = u.getDepartment();
            u.setDepartment(d.getNewDepartment());
            if (d.getNewDepartment().getCompany() != null) u.setCompany(d.getNewDepartment().getCompany());
            // Quản lý trực tiếp đang là trưởng phòng cũ thì chuyển sang trưởng phòng mới
            User newHead = d.getNewDepartment().getManager();
            if (from != null && u.getManager() != null && from.getManager() != null
                    && u.getManager().getId().equals(from.getManager().getId())) {
                u.setManager(newHead != null && !newHead.getId().equals(u.getId()) ? newHead : null);
            }
        }
        if (d.getNewPosition() != null) u.setPosition(d.getNewPosition());
        if (d.getNewSalary() != null) u.setBaseSalary(d.getNewSalary());
        d.setStatus(DecisionStatus.APPLIED);
        d.setAppliedAt(Instant.now());
    }

    /** Nhân viên nghỉ việc: đề xuất chờ duyệt và quyết định chưa tới ngày hiệu lực bị hủy. */
    @Transactional
    public void cancelOnResign(Long userId) {
        for (CareerDecision d : repository.findByUserIdAndStatusIn(userId, List.of(DecisionStatus.PENDING, DecisionStatus.APPROVED))) {
            d.setStatus(DecisionStatus.REJECTED);
            if (d.getReviewedAt() == null) d.setReviewedAt(Instant.now());
            d.setReviewNote(AUTO_CANCEL_NOTE);
        }
    }

    // ---------- Quy tắc ----------

    private void snapshot(CareerDecision d, User u) {
        d.setOldDepartment(u.getDepartment());
        d.setOldPosition(u.getPosition());
        d.setOldSalary(u.getBaseSalary());
    }

    private void validate(CareerDecision d, User u) {
        LocalDate eff = d.getEffectiveDate();
        if (u.getStartDate() != null && eff.isBefore(u.getStartDate())) {
            throw new BadRequestException("Ngày hiệu lực không được trước ngày vào làm (" + VN_DATE.format(u.getStartDate()) + ")");
        }
        if (eff.isAfter(ContractService.today().plusYears(1))) {
            throw new BadRequestException("Ngày hiệu lực tối đa một năm kể từ hôm nay");
        }
        Optional<LocalDate> last = repository.lastAppliedDate(u.getId());
        if (last.isPresent() && eff.isBefore(last.get())) {
            throw new BadRequestException("Đã có quyết định hiệu lực từ " + VN_DATE.format(last.get())
                    + "; ngày hiệu lực của quyết định mới không được trước ngày này");
        }
        switch (d.getType()) {
            case APPOINTMENT -> {
                if (d.getNewPosition() == null) throw new BadRequestException("Bổ nhiệm phải chọn vị trí mới khác vị trí hiện tại");
            }
            case SALARY_INCREASE -> {
                if (d.getNewDepartment() != null || d.getNewPosition() != null) {
                    throw new BadRequestException("Tăng lương không đổi phòng ban, vị trí; hãy dùng bổ nhiệm hoặc điều chuyển");
                }
                if (d.getNewSalary() == null || (d.getOldSalary() != null && d.getNewSalary() <= d.getOldSalary())) {
                    throw new BadRequestException("Lương mới phải cao hơn lương hiện tại");
                }
            }
            case TRANSFER -> {
                if (d.getNewDepartment() == null) throw new BadRequestException("Điều chuyển phải chọn phòng ban mới khác phòng hiện tại");
            }
            case DEMOTION -> {
                if (d.getNewSalary() == null || d.getOldSalary() == null || d.getNewSalary() >= d.getOldSalary()) {
                    throw new BadRequestException("Giáng chức phải có lương mới thấp hơn lương hiện tại");
                }
            }
        }
        Department dept = d.targetDepartment();
        Position pos = d.targetPosition();
        // Vị trí gắn với một phòng chỉ giao cho nhân viên phòng đó (kể cả phòng con)
        if (pos != null && pos.getDepartment() != null && (dept == null
                || !departmentService.withDescendants(Set.of(pos.getDepartment().getId())).contains(dept.getId()))) {
            throw new BadRequestException("Vị trí " + pos.getName() + " thuộc " + pos.getDepartment().getName()
                    + ", không giao cho nhân viên " + (dept == null ? "chưa có phòng ban" : dept.getName()) + "; hãy chọn vị trí khác");
        }
        if (pos != null && !pos.acceptsSalary(d.targetSalary())) {
            throw new BadRequestException("Lương " + (d.getNewSalary() == null ? "hiện tại" : "mới")
                    + " không nằm trong khung lương của vị trí " + pos.getName());
        }
        // Trưởng phòng phải đổi trưởng phòng trước khi chuyển đi
        if (d.getNewDepartment() != null) {
            for (Department managed : departments.findByManagerId(u.getId())) {
                throw new BadRequestException(u.getName() + " đang là trưởng phòng " + managed.getName()
                        + ", hãy chọn trưởng phòng khác trước khi điều chuyển");
            }
        }
    }

    private String nextNumber() {
        String prefix = "QD" + ContractService.today().getYear() + "-";
        int next = repository.maxNumber(prefix + "%").map(s -> Integer.parseInt(s.substring(prefix.length())) + 1).orElse(1);
        String no = prefix + String.format("%04d", next);
        while (repository.existsByDecisionNo(no)) no = prefix + String.format("%04d", ++next);
        return no;
    }

    static String label(DecisionType t) {
        return switch (t) {
            case APPOINTMENT -> "Bổ nhiệm";
            case SALARY_INCREASE -> "Tăng lương";
            case TRANSFER -> "Điều chuyển";
            case DEMOTION -> "Giáng chức";
        };
    }

    private static boolean same(Department a, Department b) {
        return b != null && Objects.equals(a.getId(), b.getId());
    }

    private static boolean same(Position a, Position b) {
        return b != null && Objects.equals(a.getId(), b.getId());
    }

    /** Lương: Phòng nhân sự và chính chủ thấy hết; Trưởng phòng chỉ thấy lương mới của đề xuất mình lập. */
    private DecisionResponse view(CareerDecision d, Long callerId, boolean full) {
        boolean own = d.getUser().getId().equals(callerId);
        boolean proposedByMe = d.getProposedBy().getId().equals(callerId);
        return DecisionResponse.from(d, full || own, full || own || proposedByMe);
    }

    private Specification<CareerDecision> spec(Filter f, Long callerId) {
        Optional<Set<Long>> visible = scope.departmentIds(callerId);
        Set<Long> filterDepts = f.departmentId() == null ? null : departmentService.withDescendants(Set.of(f.departmentId()));
        String kw = Texts.likePattern(f.keyword());
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            if (f.status() != null) and.add(cb.equal(root.get("status"), f.status()));
            if (f.type() != null) and.add(cb.equal(root.get("type"), f.type()));
            if (f.userId() != null) and.add(cb.equal(user.get("id"), f.userId()));
            and.add(cb.or(cb.like(cb.lower(user.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(root.get("decisionNo"), "")), kw, '!')));
            if (filterDepts != null) and.add(user.get("department").get("id").in(filterDepts));
            if (visible.isPresent()) {
                Predicate inDept = visible.get().isEmpty() ? cb.disjunction() : user.get("department").get("id").in(visible.get());
                and.add(cb.or(inDept, cb.equal(user.get("manager").get("id"), callerId)));
                and.add(cb.notEqual(user.get("id"), callerId));
            }
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private CareerDecision get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy quyết định có id " + id));
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + id));
    }
}
