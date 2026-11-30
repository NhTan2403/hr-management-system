package vn.stu.mvp.user;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.auth.RefreshTokenRepository;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.company.Company;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;

@Service
public class UserService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "email", "age", "createdAt");

    private final UserRepository repository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository repository, CompanyRepository companyRepository,
                       RoleRepository roleRepository, RefreshTokenRepository refreshTokenRepository,
                       LeaveRequestRepository leaveRequestRepository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(String keyword, Long companyId, Pageable pageable) {
        String pattern = Texts.likePattern(keyword);
        Page<User> page = companyId == null
                ? repository.search(pattern, Sorts.only(pageable, SORTABLE))
                : repository.searchInCompany(pattern, companyId, Sorts.only(pageable, SORTABLE));
        return PageResponse.from(page.map(UserResponse::from));
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(get(id));
    }

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmail(email)) {
            throw new ConflictException("Email đã được sử dụng");
        }
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        // Mật khẩu do quản trị viên đặt chỉ là mật khẩu tạm
        user.setMustChangePassword(true);
        user.setName(request.name().trim());
        user.setAge(request.age());
        user.setGender(request.gender());
        user.setAddress(Texts.trimToNull(request.address()));
        user.setAvatar(Texts.trimToNull(request.avatar()));
        user.setCompany(loadCompany(request.companyId()));
        Set<Role> roles = loadRoles(request.roleIds());
        // Không chọn vai trò nào thì tài khoản mới là nhân viên thường
        if (roles.isEmpty()) roleRepository.findByName(Role.USER).ifPresent(roles::add);
        user.setRoles(roles);
        return UserResponse.from(repository.save(user));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request, Long currentUserId) {
        User user = get(id);
        Set<Role> roles = loadRoles(request.roleIds());
        boolean wasSuperAdmin = hasSuperAdmin(user.getRoles());
        if (wasSuperAdmin && !hasSuperAdmin(roles)) {
            if (id.equals(currentUserId)) {
                throw new BadRequestException("Không thể tự gỡ vai trò SUPER_ADMIN của chính mình");
            }
            if (repository.countByRoleName(Role.SUPER_ADMIN) <= 1) {
                throw new BadRequestException("Hệ thống phải còn ít nhất một tài khoản SUPER_ADMIN");
            }
        }
        user.setName(request.name().trim());
        user.setAge(request.age());
        user.setGender(request.gender());
        user.setAddress(Texts.trimToNull(request.address()));
        user.setAvatar(Texts.trimToNull(request.avatar()));
        user.setCompany(loadCompany(request.companyId()));
        user.setRoles(roles);
        return UserResponse.from(repository.saveAndFlush(user));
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
        refreshTokenRepository.deleteByUserId(id);
        leaveRequestRepository.deleteByUserId(id);
        leaveRequestRepository.clearReviewer(id);
        repository.delete(user);
    }

    private User get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người dùng có id " + id));
    }

    private static boolean hasSuperAdmin(Set<Role> roles) {
        return roles.stream().anyMatch(r -> Role.SUPER_ADMIN.equals(r.getName()));
    }

    private Company loadCompany(Long companyId) {
        if (companyId == null) return null;
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy công ty có id " + companyId));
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
