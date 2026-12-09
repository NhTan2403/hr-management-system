package vn.stu.mvp.contract;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.EmploymentType;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Hợp đồng lao động (DESIGN_V3 mục 6 – M3).
 * Nháp → (kích hoạt) Hiệu lực → Hết hạn (tự động khi qua ngày hết hạn) hoặc Chấm dứt (chấm dứt sớm).
 * Hợp đồng hiệu lực là nguồn của lương, phụ cấp, vị trí trong hồ sơ: tới ngày hiệu lực thì chép vào users.
 */
@Service
public class ContractService {

    /** Ngày làm việc tính theo giờ Việt Nam (máy chủ host chạy giờ UTC). */
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int EXPIRING_DAYS = 30;
    static final int MAX_PROBATION_DAYS = 180;
    static final int MAX_FIXED_TERM_MONTHS = 36;
    private static final Set<String> SORTABLE = Set.of("id", "contractNo", "startDate", "endDate", "salary", "createdAt");
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Các nhóm lọc nhanh trên trang hợp đồng. */
    public enum View { ACTIVE, PROBATION, EXPIRING, EXPIRED, TERMINATED, DRAFT }

    public record Filter(String keyword, View view, ContractType type, Long userId, Long departmentId) {
    }

    /** Số liệu cho các thẻ đầu trang. withoutContract: nhân viên đang làm chưa có hợp đồng hiệu lực. */
    public record Stats(long active, long probation, long expiringSoon, long expired, long draft, long withoutContract) {
    }

    /** Nhân viên chưa có hợp đồng hiệu lực. */
    public record Uncovered(Long id, String employeeCode, String name, String avatar, String department,
                            String position, LocalDate startDate, String employmentType) {
    }

    private final ContractRepository repository;
    private final UserRepository users;
    private final PositionRepository positions;
    private final DepartmentService departments;

    public ContractService(ContractRepository repository, UserRepository users, PositionRepository positions,
                           DepartmentService departments) {
        this.repository = repository;
        this.users = users;
        this.positions = positions;
        this.departments = departments;
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    // ---------- Đọc ----------

    @Transactional(readOnly = true)
    public PageResponse<ContractResponse> findAll(Filter filter, Pageable pageable) {
        LocalDate today = today();
        Set<Long> departmentIds = filter.departmentId() == null ? null
                : departments.withDescendants(Set.of(filter.departmentId()));
        String kw = Texts.likePattern(filter.keyword());
        Specification<Contract> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            and.add(cb.or(cb.like(cb.lower(root.get("contractNo")), kw, '!'), cb.like(cb.lower(user.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!')));
            if (filter.type() != null) and.add(cb.equal(root.get("type"), filter.type()));
            if (filter.userId() != null) and.add(cb.equal(user.get("id"), filter.userId()));
            if (departmentIds != null) and.add(user.get("department").get("id").in(departmentIds));
            if (filter.view() != null) {
                switch (filter.view()) {
                    case ACTIVE -> and.add(cb.equal(root.get("status"), ContractStatus.ACTIVE));
                    case PROBATION -> and.add(cb.and(cb.equal(root.get("status"), ContractStatus.ACTIVE),
                            cb.equal(root.get("type"), ContractType.PROBATION)));
                    case EXPIRING -> and.add(cb.and(cb.equal(root.get("status"), ContractStatus.ACTIVE),
                            cb.between(root.get("endDate"), today, today.plusDays(EXPIRING_DAYS))));
                    case EXPIRED -> and.add(cb.equal(root.get("status"), ContractStatus.EXPIRED));
                    case TERMINATED -> and.add(cb.equal(root.get("status"), ContractStatus.TERMINATED));
                    case DRAFT -> and.add(cb.equal(root.get("status"), ContractStatus.DRAFT));
                }
            }
            return cb.and(and.toArray(Predicate[]::new));
        };
        Page<Contract> page = repository.findAll(spec, Sorts.only(pageable, SORTABLE));
        return PageResponse.from(page.map(c -> ContractResponse.from(c, today)));
    }

    @Transactional(readOnly = true)
    public ContractResponse findById(Long id) {
        return ContractResponse.from(get(id), today());
    }

    /** Hợp đồng của chính người gọi (không gồm bản nháp). */
    @Transactional(readOnly = true)
    public List<ContractResponse> mine(Long userId) {
        LocalDate today = today();
        return repository.findByUserIdAndStatusInOrderByStartDateDesc(userId,
                        List.of(ContractStatus.ACTIVE, ContractStatus.EXPIRED, ContractStatus.TERMINATED)).stream()
                .map(c -> ContractResponse.from(c, today)).toList();
    }

    @Transactional(readOnly = true)
    public Stats stats() {
        LocalDate today = today();
        return new Stats(repository.countByStatus(ContractStatus.ACTIVE),
                repository.countByStatusAndType(ContractStatus.ACTIVE, ContractType.PROBATION),
                repository.countByStatusAndEndDateBetween(ContractStatus.ACTIVE, today, today.plusDays(EXPIRING_DAYS)),
                repository.countByStatus(ContractStatus.EXPIRED),
                repository.countByStatus(ContractStatus.DRAFT),
                users.count(uncoveredSpec(today)));
    }

    @Transactional(readOnly = true)
    public PageResponse<Uncovered> uncovered(Pageable pageable) {
        Page<User> page = users.findAll(uncoveredSpec(today()),
                Sorts.only(pageable, Set.of("name", "employeeCode", "startDate")));
        return PageResponse.from(page.map(u -> new Uncovered(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                u.getDepartment() == null ? null : u.getDepartment().getName(),
                u.getPosition() == null ? null : u.getPosition().getName(), u.getStartDate(),
                u.getEmploymentType() == null ? null : u.getEmploymentType().name())));
    }

    /** Nhân viên (có mã NV, chưa nghỉ việc) không có hợp đồng nào đang hiệu lực tính tới hôm nay. */
    private static Specification<User> uncoveredSpec(LocalDate today) {
        return (root, query, cb) -> {
            Subquery<Long> active = query.subquery(Long.class);
            var c = active.from(Contract.class);
            active.select(c.get("id")).where(cb.equal(c.get("user"), root),
                    cb.equal(c.get("status"), ContractStatus.ACTIVE), cb.lessThanOrEqualTo(c.get("startDate"), today));
            return cb.and(cb.isNotNull(root.get("employeeCode")), cb.notEqual(root.get("status"), EmployeeStatus.RESIGNED),
                    cb.not(cb.exists(active)));
        };
    }

    // ---------- Ghi ----------

    @Transactional
    public ContractResponse create(ContractRequest request) {
        Contract contract = new Contract();
        apply(contract, request);
        return ContractResponse.from(repository.save(contract), today());
    }

    @Transactional
    public ContractResponse update(Long id, ContractRequest request) {
        Contract contract = get(id);
        if (contract.getStatus() != ContractStatus.DRAFT) {
            throw new BadRequestException("Chỉ sửa được hợp đồng còn ở trạng thái Nháp. Muốn thay đổi hợp đồng đã ký, "
                    + "hãy chấm dứt và lập hợp đồng mới");
        }
        apply(contract, request);
        return ContractResponse.from(repository.saveAndFlush(contract), today());
    }

    @Transactional
    public void delete(Long id) {
        Contract contract = get(id);
        if (contract.getStatus() != ContractStatus.DRAFT) {
            throw new BadRequestException("Chỉ xóa được hợp đồng Nháp; hợp đồng đã ký được giữ lại làm hồ sơ");
        }
        repository.delete(contract);
    }

    /** Ký và đưa hợp đồng vào hiệu lực. Tới ngày hiệu lực thì lương, phụ cấp, vị trí được cập nhật vào hồ sơ. */
    @Transactional
    public ContractResponse activate(Long id, ContractActionRequests.Activate request) {
        Contract contract = get(id);
        if (contract.getStatus() != ContractStatus.DRAFT) {
            throw new BadRequestException("Hợp đồng đã được kích hoạt hoặc đã kết thúc");
        }
        User user = contract.getUser();
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Nhân viên đã nghỉ việc, không kích hoạt hợp đồng được");
        }
        LocalDate today = today();
        if (contract.getEndDate() != null && contract.getEndDate().isBefore(today)) {
            throw new BadRequestException("Hợp đồng đã qua ngày hết hạn, không kích hoạt được");
        }
        // Vị trí trên hợp đồng phải còn hợp với phòng ban hiện tại (phòng có thể đã đổi sau khi lập nháp)
        checkPosition(contract.getPosition(), user, contract.getSalary());
        for (Contract other : repository.findByUserIdAndStatusOrderByStartDateDesc(user.getId(), ContractStatus.ACTIVE)) {
            if (other.overlaps(contract.getStartDate(), contract.getEndDate())) {
                String until = other.lastDay() == null ? "không thời hạn" : "đến " + other.lastDay().format(VN_DATE);
                throw new BadRequestException("Trùng thời gian với hợp đồng " + other.getContractNo() + " đang hiệu lực ("
                        + until + "). Hãy chấm dứt hợp đồng đó hoặc chọn ngày hiệu lực sau ngày kết thúc của nó");
            }
        }
        LocalDate signed = request == null || request.signedDate() == null
                ? (contract.getSignedDate() == null ? today : contract.getSignedDate()) : request.signedDate();
        if (signed.isAfter(today)) throw new BadRequestException("Ngày ký không được sau hôm nay");
        contract.setSignedDate(signed);
        contract.setStatus(ContractStatus.ACTIVE);
        if (!contract.getStartDate().isAfter(today)) applyToProfile(contract);
        return ContractResponse.from(repository.saveAndFlush(contract), today);
    }

    /** Chấm dứt hợp đồng đang hiệu lực trước hạn. Lương trong hồ sơ giữ nguyên tới khi có hợp đồng mới. */
    @Transactional
    public ContractResponse terminate(Long id, ContractActionRequests.Terminate request) {
        Contract contract = get(id);
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw new BadRequestException("Chỉ chấm dứt được hợp đồng đang hiệu lực");
        }
        if (contract.getEndDate() != null && request.date().isAfter(contract.getEndDate())) {
            throw new BadRequestException("Ngày chấm dứt không được sau ngày hết hạn của hợp đồng ("
                    + contract.getEndDate().format(VN_DATE) + ")");
        }
        if (contract.getSignedDate() != null && request.date().isBefore(contract.getSignedDate())) {
            throw new BadRequestException("Ngày chấm dứt không được trước ngày ký hợp đồng");
        }
        String reason = "Lý do chấm dứt: " + request.reason().trim();
        String note = contract.getNote() == null ? reason : contract.getNote() + "\n" + reason;
        if (note.length() > 500) throw new BadRequestException("Ghi chú và lý do chấm dứt cộng lại tối đa 500 ký tự");
        contract.setNote(note);
        contract.setTerminatedDate(request.date());
        contract.setStatus(ContractStatus.TERMINATED);
        return ContractResponse.from(repository.saveAndFlush(contract), today());
    }

    /** Nhân viên nghỉ việc: hợp đồng đang hiệu lực kết thúc theo ngày nghỉ việc. */
    @Transactional
    public void endForResignation(Long userId, LocalDate resignDate) {
        for (Contract c : repository.findByUserIdAndStatusOrderByStartDateDesc(userId, ContractStatus.ACTIVE)) {
            if (c.getEndDate() != null && c.getEndDate().isBefore(resignDate)) {
                c.setStatus(ContractStatus.EXPIRED);
            } else {
                c.setStatus(ContractStatus.TERMINATED);
                c.setTerminatedDate(resignDate);
                String reason = "Chấm dứt do nhân viên nghỉ việc";
                String note = c.getNote() == null ? reason : c.getNote() + "\n" + reason;
                c.setNote(note.length() > 500 ? note.substring(0, 500) : note);
            }
        }
    }

    /**
     * Việc hằng ngày (và mỗi lần khởi động, vì máy chủ host có thể ngủ qua giờ chạy):
     * 1. Hợp đồng đã kích hoạt tới ngày hiệu lực → cập nhật lương, phụ cấp, vị trí vào hồ sơ.
     * 2. Hợp đồng hiệu lực đã qua ngày hết hạn → Hết hạn.
     * Trả về [số hợp đồng vừa áp dụng, số hợp đồng vừa hết hạn].
     */
    @Transactional
    public int[] runDaily() {
        LocalDate today = today();
        List<Contract> due = repository.findByStatusAndAppliedAtIsNullAndStartDateLessThanEqualOrderByStartDateAsc(
                ContractStatus.ACTIVE, today);
        due.forEach(this::applyToProfile);
        List<Contract> expired = repository.findByStatusAndEndDateBefore(ContractStatus.ACTIVE, today);
        expired.forEach(c -> c.setStatus(ContractStatus.EXPIRED));
        return new int[] {due.size(), expired.size()};
    }

    // ---------- Nội bộ ----------

    private void applyToProfile(Contract contract) {
        User user = contract.getUser();
        user.setBaseSalary(contract.getSalary());
        user.setAllowance(contract.getAllowance());
        if (contract.getPosition() != null) user.setPosition(contract.getPosition());
        if (contract.getType() == ContractType.PROBATION) {
            user.setEmploymentType(EmploymentType.PROBATION);
        } else {
            if (user.getEmploymentType() != EmploymentType.PART_TIME) user.setEmploymentType(EmploymentType.FULL_TIME);
            if (user.getOfficialDate() == null) user.setOfficialDate(contract.getStartDate());
        }
        if (user.getStartDate() == null) user.setStartDate(contract.getStartDate());
        contract.setAppliedAt(Instant.now());
    }

    private void apply(Contract contract, ContractRequest r) {
        User user = users.findById(r.userId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + r.userId()));
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Nhân viên đã nghỉ việc, không lập hợp đồng mới được");
        }
        checkDates(r.type(), r.startDate(), r.endDate());
        Position position = r.positionId() == null ? null : positions.findById(r.positionId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vị trí có id " + r.positionId()));
        checkPosition(position, user, r.salary());
        String no = Texts.trimToNull(r.contractNo());
        if (no == null) {
            no = contract.getContractNo() != null ? contract.getContractNo() : nextNumber(r.startDate());
        } else {
            no = no.toUpperCase();
            boolean taken = contract.getId() == null ? repository.existsByContractNoIgnoreCase(no)
                    : repository.existsByContractNoIgnoreCaseAndIdNot(no, contract.getId());
            if (taken) throw new ConflictException("Số hợp đồng đã tồn tại");
        }
        if (r.signedDate() != null && r.signedDate().isAfter(today())) {
            throw new BadRequestException("Ngày ký không được sau hôm nay");
        }
        contract.setContractNo(no);
        contract.setUser(user);
        contract.setType(r.type());
        contract.setPosition(position);
        contract.setStartDate(r.startDate());
        contract.setEndDate(r.type() == ContractType.INDEFINITE ? null : r.endDate());
        contract.setSalary(r.salary());
        contract.setAllowance(r.allowance());
        contract.setSignedDate(r.signedDate());
        contract.setNote(Texts.trimToNull(r.note()));
    }

    /** Thời hạn theo loại hợp đồng (Bộ luật Lao động 2019: thử việc tối đa 180 ngày, có thời hạn tối đa 36 tháng). */
    static void checkDates(ContractType type, LocalDate start, LocalDate end) {
        if (type == ContractType.INDEFINITE) {
            if (end != null) throw new BadRequestException("Hợp đồng không xác định thời hạn không có ngày hết hạn");
            return;
        }
        if (end == null) throw new BadRequestException("Hợp đồng thử việc / xác định thời hạn phải có ngày hết hạn");
        if (!end.isAfter(start)) throw new BadRequestException("Ngày hết hạn phải sau ngày hiệu lực");
        if (type == ContractType.PROBATION && ChronoUnit.DAYS.between(start, end) + 1 > MAX_PROBATION_DAYS) {
            throw new BadRequestException("Thời gian thử việc tối đa " + MAX_PROBATION_DAYS + " ngày");
        }
        if (type == ContractType.FIXED_TERM && end.isAfter(start.plusMonths(MAX_FIXED_TERM_MONTHS))) {
            throw new BadRequestException("Hợp đồng xác định thời hạn tối đa " + MAX_FIXED_TERM_MONTHS + " tháng");
        }
    }

    /** Vị trí gắn phòng ban chỉ dùng cho nhân viên phòng đó (kể cả phòng con); lương phải trong khung của vị trí. */
    private void checkPosition(Position position, User user, Long salary) {
        if (position == null) return;
        Department pd = position.getDepartment();
        Department ud = user.getDepartment();
        if (pd != null && (ud == null || !departments.withDescendants(Set.of(pd.getId())).contains(ud.getId()))) {
            throw new BadRequestException("Vị trí " + position.getName() + " thuộc " + pd.getName()
                    + ", không dùng cho nhân viên phòng " + (ud == null ? "(chưa có phòng)" : ud.getName()));
        }
        if (!position.acceptsSalary(salary)) {
            throw new BadRequestException("Lương hợp đồng không nằm trong khung lương của vị trí " + position.getName());
        }
    }

    /** Số tự cấp dạng HD2026-0001 theo năm của ngày hiệu lực. */
    private String nextNumber(LocalDate start) {
        String prefix = "HD" + start.getYear() + "-";
        int next = repository.findTopByContractNoStartingWithOrderByContractNoDesc(prefix)
                .map(c -> c.getContractNo().substring(prefix.length()))
                .filter(s -> s.matches("\\d+"))
                .map(s -> Integer.parseInt(s) + 1).orElse(1);
        String no;
        do {
            no = prefix + String.format("%04d", next++);
        } while (repository.existsByContractNoIgnoreCase(no));
        return no;
    }

    private Contract get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy hợp đồng có id " + id));
    }
}
