package vn.stu.mvp.permission;

import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;

@Service
public class PermissionService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "apiPath", "method", "module", "createdAt");

    private final PermissionRepository repository;

    public PermissionService(PermissionRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PermissionResponse> findAll(String keyword, Pageable pageable) {
        return PageResponse.from(repository.search(Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE))
                .map(PermissionResponse::from));
    }

    @Transactional(readOnly = true)
    public PermissionResponse findById(Long id) {
        return PermissionResponse.from(get(id));
    }

    @Transactional
    public PermissionResponse create(PermissionRequest request) {
        if (repository.existsByApiPathAndMethod(request.apiPath().trim(), request.method())) {
            throw new ConflictException("Đã có quyền cho đường dẫn và phương thức này");
        }
        Permission permission = new Permission();
        apply(permission, request);
        return PermissionResponse.from(repository.save(permission));
    }

    @Transactional
    public PermissionResponse update(Long id, PermissionRequest request) {
        Permission permission = get(id);
        if (repository.existsByApiPathAndMethodAndIdNot(request.apiPath().trim(), request.method(), id)) {
            throw new ConflictException("Đã có quyền cho đường dẫn và phương thức này");
        }
        apply(permission, request);
        return PermissionResponse.from(repository.saveAndFlush(permission));
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        repository.detachFromRoles(id);
        repository.deleteById(id);
    }

    private Permission get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy quyền có id " + id));
    }

    private void apply(Permission permission, PermissionRequest request) {
        permission.setName(request.name().trim());
        permission.setApiPath(request.apiPath().trim());
        permission.setMethod(request.method());
        permission.setModule(request.module().trim().toUpperCase());
    }
}
