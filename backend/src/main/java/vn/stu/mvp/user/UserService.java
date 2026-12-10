package vn.stu.mvp.user;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.auth.RefreshTokenRepository;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.ForbiddenException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.profile.DependentRepository;
import vn.stu.mvp.profile.ProfileItemService;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.security.DataScope;

/** Hồ sơ nhân sự (kèm tài khoản đăng nhập). */
@Service
public class UserService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "email", "employeeCode", "startDate",
            "dateOfBirth", "baseSalary", "createdAt");
    /** Vai trò Phòng nhân sự được tự gán; vai trò khác chỉ Quản trị viên gán. */
    private static final Set<String> HR_ASSIGNABLE_ROLES = Set.of(Role.USER, "MANAGER");

    /** Bộ lọc danh sách nhân sự. */
    public record Filter(String keyword, EmployeeStatus status, Long departmentId, Long positionId,
                         EmploymentType employmentType, Long companyId) {
    }

    private final UserRepository repository;
    private final CompanyRepository companyRepository;
    private final DepartmentRepository departmentRepository;
    private final DepartmentService departmentService;
    private final PositionRepository positionRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final ProfileItemService profileItems;
    private final DependentRepository dependents;
    private final DataScope scope;
    private final PasswordEncoder passwordEncoder;
    private final ContractRepository contracts;
    private final ContractService contractService;
    private final vn.stu.mvp.attendance.ShiftRepository shiftRepository;
    private final vn.stu.mvp.attendance.AttendanceRepository attendances;
    private final vn.stu.mvp.leave.LeaveBalanceRepository leaveBalances;
    private final vn.stu.mvp.leave.LeaveService leaveService;
    private final vn.stu.mvp.decision.CareerDecisionRepository decisions;
    private final vn.stu.mvp.decision.DecisionService decisionService;
    private final vn.stu.mvp.payroll.PayslipRepository payslips;
    private final vn.stu.mvp.payroll.PayrollPeriodRepository payrollPeriods;
    private final vn.stu.mvp.reward.RewardDisciplineRepository rewards;
    private final vn.stu.mvp.announcement.AnnouncementRepository announcements;
    private final vn.stu.mvp.announcement.AnnouncementReadRepository announcementReads;
    private final vn.stu.mvp.asset.AssetAssignmentRepository assetAssignments;

    public UserService(UserRepository repository, CompanyRepository companyRepository,
                       DepartmentRepository departmentRepository, DepartmentService departmentService,
                       PositionRepository positionRepository, RoleRepository roleRepository,
                       RefreshTokenRepository refreshTokenRepository, LeaveRequestRepository leaveRequestRepository,
                       ProfileItemService profileItems, DependentRepository dependents, DataScope scope,
                       PasswordEncoder passwordEncoder, ContractRepository contracts,
                       ContractService contractService, vn.stu.mvp.attendance.ShiftRepository shiftRepository,
                       vn.stu.mvp.attendance.AttendanceRepository attendances,
                       vn.stu.mvp.leave.LeaveBalanceRepository leaveBalances, vn.stu.mvp.leave.LeaveService leaveService,
                       vn.stu.mvp.decision.CareerDecisionRepository decisions,
                       vn.stu.mvp.decision.DecisionService decisionService,
                       vn.stu.mvp.payroll.PayslipRepository payslips, vn.stu.mvp.payroll.PayrollPeriodRepository payrollPeriods,
                       vn.stu.mvp.reward.RewardDisciplineRepository rewards,
                       vn.stu.mvp.announcement.AnnouncementRepository announcements,
                       vn.stu.mvp.announcement.AnnouncementReadRepository announcementReads,
                       vn.stu.mvp.asset.AssetAssignmentRepository assetAssignments) {
        this.assetAssignments = assetAssignments;
        this.rewards = rewards;
        this.announcements = announcements;
        this.announcementReads = announcementReads;
        this.payslips = payslips;
        this.payrollPeriods = payrollPeriods;
        this.decisions = decisions;
        this.decisionService = decisionService;
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.departmentRepository = departmentRepository;
        this.departmentService = departmentService;
        this.positionRepository = positionRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.profileItems = profileItems;
        this.dependents = dependents;
        this.scope = scope;
        this.passwordEncoder = passwordEncoder;
        this.contracts = contracts;
        this.contractService = contractService;
        this.shiftRepository = shiftRepository;
        this.attendances = attendances;
        this.leaveBalances = leaveBalances;
        this.leaveService = leaveService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(Filter filter, Pageable pageable, Long callerId) {
        Optional<Set<Long>> visible = scope.departmentIds(callerId);
        Set<Long> departmentIds = filter.departmentId() == null ? null
                : departmentService.withDescendants(Set.of(filter.departmentId()));
        String kw = Texts.likePattern(filter.keyword());
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            and.add(cb.or(cb.like(cb.lower(root.get("name")), kw, '!'), cb.like(cb.lower(root.get("email")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(root.get("employeeCode"), "")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), kw, '!')));
            if (filter.status() != null) and.add(cb.equal(root.get("status"), filter.status()));
            if (departmentIds != null) and.add(root.get("department").get("id").in(departmentIds));
            if (filter.positionId() != null) and.add(cb.equal(root.get("position").get("id"), filter.positionId()));
            if (filter.employmentType() != null) and.add(cb.equal(root.get("employmentType"), filter.employmentType()));
            if (filter.companyId() != null) and.add(cb.equal(root.get("company").get("id"), filter.companyId()));
            visible.ifPresent(ids -> and.add(cb.or(
                    ids.isEmpty() ? cb.disjunction() : root.get("department").get("id").in(ids),
                    cb.equal(root.get("manager").get("id"), callerId))));
            return cb.and(and.toArray(Predicate[]::new));
        };
        Page<User> page = repository.findAll(spec, Sorts.only(pageable, SORTABLE));
        Map<Long, Long> deps = dependents.countTaxDeduction(page.map(User::getId).getContent());
        boolean showSalary = visible.isEmpty();
        Set<Long> managed = page.isEmpty() ? Set.of() : contracts.findUserIdsWithAppliedContract(page.map(User::getId).getContent());
        return PageResponse.from(page.map(u -> UserResponse.from(u, deps.getOrDefault(u.getId(), 0L), showSalary,
                managed.contains(u.getId()))));
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id, Long callerId) {
        User user = visibleUser(id, callerId);
        return view(user, callerId);
    }

    /** Hồ sơ đầy đủ của chính người gọi (trang "Của tôi"). */
    @Transactional(readOnly = true)
    public UserResponse me(Long callerId) {
        return view(get(callerId), callerId);
    }

    @Transactional
    public UserResponse create(UserCreateRequest request, Long callerId) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmail(email)) throw new ConflictException("Email đã được sử dụng");
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        // Mật khẩu do Phòng nhân sự / Quản trị viên đặt chỉ là mật khẩu tạm
        user.setMustChangePassword(true);
        apply(user, request);
        Set<Role> roles = resolveRoles(request.roleIds(), Set.of(), callerId);
        if (roles.isEmpty()) roleRepository.findByName(Role.USER).ifPresent(roles::add);
        user.setRoles(roles);
        return view(repository.save(user), callerId);
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request, Long callerId) {
        User user = get(id);
        // Không gửi roleIds: giữ nguyên vai trò; gửi danh sách (kể cả rỗng): thay toàn bộ.
        Set<Role> roles = request.roleIds() == null ? new LinkedHashSet<>(user.getRoles())
                : resolveRoles(request.roleIds(), user.getRoles(), callerId);
        boolean wasSuperAdmin = hasSuperAdmin(user.getRoles());
        if (wasSuperAdmin && !hasSuperAdmin(roles)) {
            if (id.equals(callerId)) {
                throw new BadRequestException("Không thể tự gỡ vai trò SUPER_ADMIN của chính mình");
            }
            if (repository.countByRoleName(Role.SUPER_ADMIN) <= 1) {
                throw new BadRequestException("Hệ thống phải còn ít nhất một tài khoản SUPER_ADMIN");
            }
        }
        apply(user, request);
        user.setRoles(roles);
        return view(repository.saveAndFlush(user), callerId);
    }

    /** Đổi tình trạng: đang làm / tạm nghỉ / nghỉ việc. Nghỉ việc thì đăng xuất mọi thiết bị. */
    @Transactional
    public UserResponse changeStatus(Long id, StatusRequest request, Long callerId) {
        User user = get(id);
        if (request.status() == EmployeeStatus.RESIGNED) {
            if (id.equals(callerId)) throw new BadRequestException("Không thể tự cho chính mình nghỉ việc");
            if (request.date() == null) throw new BadRequestException("Vui lòng nhập ngày nghỉ việc");
            if (Texts.trimToNull(request.reason()) == null) throw new BadRequestException("Vui lòng nhập lý do nghỉ việc");
            if (user.getStartDate() != null && request.date().isBefore(user.getStartDate())) {
                throw new BadRequestException("Ngày nghỉ việc không được trước ngày bắt đầu làm việc");
            }
            if (hasSuperAdmin(user.getRoles()) && repository.countByRoleName(Role.SUPER_ADMIN) <= 1) {
                throw new BadRequestException("Hệ thống phải còn ít nhất một tài khoản SUPER_ADMIN");
            }
            for (Department managed : departmentRepository.findByManagerId(id)) {
                throw new BadRequestException("Nhân viên đang là trưởng phòng " + managed.getName()
                        + ", hãy chọn trưởng phòng khác trước khi cho nghỉ việc");
            }
            int holding = assetAssignments.findByUserIdAndReturnedDateIsNull(id).size();
            if (holding > 0) {
                throw new BadRequestException("Nhân viên còn giữ " + holding + " tài sản của công ty, hãy thu hồi hết trước khi cho nghỉ việc");
            }
            contractService.endForResignation(id, request.date());
            leaveService.rejectPendingOnResign(id);
            decisionService.cancelOnResign(id);
            user.setResignDate(request.date());
            user.setResignReason(request.reason().trim());
            refreshTokenRepository.deleteByUserId(id);
        } else {
            user.setResignDate(null);
            user.setResignReason(null);
        }
        user.setStatus(request.status());
        return view(repository.saveAndFlush(user), callerId);
    }

    /** Quản trị viên / Phòng nhân sự cấp mật khẩu tạm mới; người dùng phải đổi ở lần đăng nhập sau. */
    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request) {
        User user = get(id);
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Nhân viên đã nghỉ việc, không cấp lại mật khẩu được");
        }
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setMustChangePassword(true);
        repository.save(user);
        refreshTokenRepository.deleteByUserId(id);
    }

    @Transactional
    public void delete(Long id, Long currentUserId) {
        User user = get(id);
        if (id.equals(currentUserId)) {
            throw new BadRequestException("Không thể xóa chính tài khoản đang đăng nhập");
        }
        if (hasSuperAdmin(user.getRoles()) && repository.countByRoleName(Role.SUPER_ADMIN) <= 1) {
            throw new BadRequestException("Hệ thống phải còn ít nhất một tài khoản SUPER_ADMIN");
        }
        if (payslips.existsByUserId(id)) {
            throw new BadRequestException("Nhân viên đã có phiếu lương nên không xóa được (cần giữ sổ lương); "
                    + "hãy cho nghỉ việc thay vì xóa");
        }
        if (decisions.existsByProposedByIdAndUserIdNot(id, id)) {
            throw new BadRequestException("Tài khoản đã lập quyết định nhân sự cho người khác nên không xóa được; "
                    + "hãy cho nghỉ việc thay vì xóa");
        }
        refreshTokenRepository.deleteByUserId(id);
        decisions.deleteByUserId(id);
        decisions.clearReviewer(id);
        payrollPeriods.clearLockedBy(id);
        rewards.deleteByUserId(id);
        rewards.clearCreatedBy(id);
        if (!assetAssignments.findByUserIdAndReturnedDateIsNull(id).isEmpty()) {
            throw new BadRequestException("Tài khoản còn giữ tài sản của công ty, hãy thu hồi trước khi xóa");
        }
        assetAssignments.deleteByUserId(id);
        assetAssignments.clearAssignedBy(id);
        announcementReads.deleteByUserId(id);
        announcements.clearCreatedBy(id);
        leaveRequestRepository.deleteByUserId(id);
        leaveRequestRepository.clearReviewer(id);
        leaveBalances.deleteByUserId(id);
        attendances.deleteByUserId(id);
        profileItems.deleteAllOf(id);
        contracts.deleteByUserId(id);
        departmentRepository.clearManager(id);
        repository.clearManager(id);
        repository.delete(user);
    }

    /** Nhân viên trong phạm vi người gọi được xem; ngoài phạm vi trả 403. */
    @Transactional(readOnly = true)
    public User visibleUser(Long id, Long callerId) {
        User user = get(id);
        if (!scope.canSee(callerId, user)) {
            throw new ForbiddenException("Bạn chỉ xem được hồ sơ nhân viên thuộc phòng mình quản lý");
        }
        return user;
    }

    public User get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + id));
    }

    private UserResponse view(User user, Long callerId) {
        boolean showSalary = user.getId().equals(callerId) || scope.isFullScope(callerId);
        long deps = dependents.countTaxDeduction(List.of(user.getId())).getOrDefault(user.getId(), 0L);
        return UserResponse.from(user, deps, showSalary, contracts.existsByUserIdAndAppliedAtIsNotNull(user.getId()));
    }

    private void apply(User user, UserProfileFields r) {
        String code = Texts.trimToNull(r.employeeCode());
        if (code != null) {
            code = code.toUpperCase();
            boolean taken = user.getId() == null ? repository.existsByEmployeeCodeIgnoreCase(code)
                    : repository.existsByEmployeeCodeIgnoreCaseAndIdNot(code, user.getId());
            if (taken) throw new ConflictException("Mã nhân viên đã tồn tại");
        }
        Department department = r.departmentId() == null ? null : departmentRepository.findById(r.departmentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phòng ban có id " + r.departmentId()));
        Position position = r.positionId() == null ? null : positionRepository.findById(r.positionId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vị trí có id " + r.positionId()));
        User manager = null;
        if (r.managerId() != null) {
            if (r.managerId().equals(user.getId())) throw new BadRequestException("Quản lý trực tiếp không được là chính nhân viên này");
            manager = get(r.managerId());
            if (manager.getStatus() == EmployeeStatus.RESIGNED) {
                throw new BadRequestException("Không thể chọn người đã nghỉ việc làm quản lý trực tiếp");
            }
        }
        // Vị trí gắn với một phòng ban chỉ giao cho nhân viên thuộc phòng đó (kể cả phòng con)
        if (position != null && position.getDepartment() != null && (department == null
                || !departmentService.withDescendants(Set.of(position.getDepartment().getId())).contains(department.getId()))) {
            throw new BadRequestException("Vị trí " + position.getName() + " thuộc " + position.getDepartment().getName()
                    + ", chỉ giao cho nhân viên của phòng này");
        }
        // Người đang là trưởng phòng thì phải đổi trưởng phòng trước khi chuyển sang phòng khác
        if (user.getId() != null) {
            for (Department managed : departmentRepository.findByManagerId(user.getId())) {
                if (department == null || !managed.getId().equals(department.getId())) {
                    throw new BadRequestException("Nhân viên đang là trưởng phòng " + managed.getName()
                            + ", hãy chọn trưởng phòng khác trước khi chuyển phòng");
                }
            }
        }
        // Từ khi có hợp đồng, lương / phụ cấp / vị trí lấy theo hợp đồng (DESIGN_V3 mục 5a), không sửa tay trên hồ sơ
        if (user.getId() != null && contracts.existsByUserIdAndAppliedAtIsNotNull(user.getId())
                && (!Objects.equals(r.baseSalary(), user.getBaseSalary()) || !Objects.equals(r.allowance(), user.getAllowance())
                    || !Objects.equals(r.positionId(), user.getPosition() == null ? null : user.getPosition().getId()))) {
            throw new BadRequestException("Lương, phụ cấp và vị trí đang lấy theo hợp đồng lao động. "
                    + "Muốn thay đổi, hãy lập hợp đồng mới cho nhân viên");
        }
        if (position != null && !position.acceptsSalary(r.baseSalary())) {
            throw new BadRequestException("Lương không nằm trong khung lương của vị trí " + position.getName());
        }
        if (r.startDate() != null && r.officialDate() != null && r.officialDate().isBefore(r.startDate())) {
            throw new BadRequestException("Ngày chính thức không được trước ngày bắt đầu làm việc");
        }
        if (r.dateOfBirth() != null && r.dateOfBirth().isAfter(LocalDate.now().minusYears(15))) {
            throw new BadRequestException("Nhân viên phải từ đủ 15 tuổi trở lên");
        }
        user.setName(r.name().trim());
        user.setEmployeeCode(code);
        user.setGender(r.gender());
        user.setDateOfBirth(r.dateOfBirth());
        user.setPhone(Texts.trimToNull(r.phone()));
        user.setAddress(Texts.trimToNull(r.address()));
        user.setAvatar(Texts.trimToNull(r.avatar()));
        user.setMaritalStatus(r.maritalStatus());
        user.setIdNumber(Texts.trimToNull(r.idNumber()));
        user.setIdIssueDate(r.idIssueDate());
        user.setIdIssuePlace(Texts.trimToNull(r.idIssuePlace()));
        // Công ty lấy theo phòng ban; chỉ chọn trực tiếp khi chưa có phòng ban hoặc phòng chưa gắn công ty
        if (department != null && department.getCompany() != null) {
            user.setCompany(department.getCompany());
        } else {
            user.setCompany(r.companyId() == null ? null : companyRepository.findById(r.companyId())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy công ty có id " + r.companyId())));
        }
        user.setDepartment(department);
        user.setPosition(position);
        user.setManager(manager);
        user.setShift(r.shiftId() == null ? null : shiftRepository.findById(r.shiftId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy ca làm việc có id " + r.shiftId())));
        user.setEmploymentType(r.employmentType());
        user.setStartDate(r.startDate());
        user.setOfficialDate(r.officialDate());
        user.setBaseSalary(r.baseSalary());
        user.setAllowance(r.allowance());
        user.setTaxCode(Texts.trimToNull(r.taxCode()));
        user.setSocialInsuranceNo(Texts.trimToNull(r.socialInsuranceNo()));
    }

    /**
     * Vai trò sau khi lưu. Quản trị viên gán tự do. Người khác (Phòng nhân sự) chỉ gán / gỡ được USER, MANAGER;
     * các vai trò khác người đó đang giữ được giữ nguyên.
     */
    private Set<Role> resolveRoles(List<Long> ids, Set<Role> current, Long callerId) {
        Set<Role> requested = loadRoles(ids);
        if (scope.isSuperAdmin(callerId)) return requested;
        Set<Role> result = new LinkedHashSet<>();
        for (Role role : requested) {
            boolean alreadyHeld = current.stream().anyMatch(c -> c.getId().equals(role.getId()));
            if (!HR_ASSIGNABLE_ROLES.contains(role.getName()) && !alreadyHeld) {
                throw new ForbiddenException("Chỉ quản trị viên được gán vai trò " + role.getName());
            }
            result.add(role);
        }
        for (Role role : current) {
            if (!HR_ASSIGNABLE_ROLES.contains(role.getName())) result.add(role);
        }
        return result;
    }

    private static boolean hasSuperAdmin(Set<Role> roles) {
        return roles.stream().anyMatch(r -> Role.SUPER_ADMIN.equals(r.getName()));
    }

    private Set<Role> loadRoles(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return new LinkedHashSet<>();
        Set<Long> wanted = new LinkedHashSet<>(ids);
        List<Role> found = roleRepository.findAllById(wanted);
        if (found.size() != wanted.size()) {
            throw new NotFoundException("Có vai trò không tồn tại trong danh sách gửi lên");
        }
        return new LinkedHashSet<>(found);
    }
}
