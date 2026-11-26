package vn.stu.mvp.role;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.permission.Permission;
import vn.stu.mvp.permission.PermissionRepository;

@Service
public class RoleService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "createdAt");

    private final RoleRepository repository;
    private final PermissionRepository permissionRepository;

    public RoleService(RoleRepository repository, PermissionRepository permissionRepository) {
        this.repository = repository;
        this.permissionRepository = permissionRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<RoleResponse> findAll(String keyword, Pageable pageable) {
        return PageResponse.from(repository.search(Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE)).map(RoleResponse::from));
    }

    @Transactional(readOnly = true)
    public RoleResponse findById(Long id) {
        return RoleResponse.from(get(id));
    }

    @Transactional
    public RoleResponse create(RoleRequest request) {
        String name = request.name().trim().toUpperCase();
        if (repository.existsByName(name)) {
            throw new ConflictException("Tên vai trò đã tồn tại");
        }
        Role role = new Role();
        role.setName(name);
        role.setDescription(Texts.trimToNull(request.description()));
        role.setPermissions(loadPermissions(request.permissionIds()));
        return RoleResponse.from(repository.save(role));
    }

    @Transactional
    public RoleResponse update(Long id, RoleRequest request) {
        Role role = get(id);
        String name = request.name().trim().toUpperCase();
        if (Role.SUPER_ADMIN.equals(role.getName()) && !Role.SUPER_ADMIN.equals(name)) {
            throw new BadRequestException("Không được đổi tên vai trò SUPER_ADMIN");
        }
        if (repository.existsByNameAndIdNot(name, id)) {
            throw new ConflictException("Tên vai trò đã tồn tại");
        }
        role.setName(name);
        role.setDescription(Texts.trimToNull(request.description()));
        role.setPermissions(loadPermissions(request.permissionIds()));
        return RoleResponse.from(repository.saveAndFlush(role));
    }

    @Transactional
    public void delete(Long id) {
        Role role = get(id);
        if (Role.SUPER_ADMIN.equals(role.getName())) {
            throw new BadRequestException("Không được xóa vai trò SUPER_ADMIN");
        }
        repository.detachFromUsers(id);
        repository.deleteById(id);
    }

    private Role get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vai trò có id " + id));
    }

    /** Danh sách gửi lên thay thế toàn bộ quyền cũ; id nào không có thì báo 404. */
    private Set<Permission> loadPermissions(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return new LinkedHashSet<>();
        Set<Long> wanted = new LinkedHashSet<>(ids);
        List<Permission> found = permissionRepository.findAllById(wanted);
        if (found.size() != wanted.size()) {
            throw new NotFoundException("Có quyền không tồn tại trong danh sách gửi lên");
        }
        return new LinkedHashSet<>(found);
    }
}
