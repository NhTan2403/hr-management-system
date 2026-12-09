package vn.stu.mvp.department;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

@Service
public class DepartmentService {

    private static final Set<String> SORTABLE = Set.of("id", "code", "name", "createdAt");

    private final DepartmentRepository repository;
    private final UserRepository users;
    private final CompanyRepository companies;
    private final PositionRepository positions;

    private final vn.stu.mvp.decision.CareerDecisionRepository decisions;

    public DepartmentService(DepartmentRepository repository, UserRepository users, CompanyRepository companies,
                             PositionRepository positions, vn.stu.mvp.decision.CareerDecisionRepository decisions) {
        this.decisions = decisions;
        this.repository = repository;
        this.users = users;
        this.companies = companies;
        this.positions = positions;
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> findAll(String keyword, Pageable pageable) {
        Map<Long, Long> counts = users.countActiveByDepartment();
        return PageResponse.from(repository.search(Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE))
                .map(d -> DepartmentResponse.from(d, counts.getOrDefault(d.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public DepartmentResponse findById(Long id) {
        return DepartmentResponse.from(get(id), users.countActiveByDepartment().getOrDefault(id, 0L));
    }

    /** Sơ đồ tổ chức: các phòng cấp cao nhất, mỗi phòng chứa phòng con; sắp theo mã. */
    @Transactional(readOnly = true)
    public List<DepartmentTreeNode> tree() {
        Map<Long, Long> counts = users.countActiveByDepartment();
        List<Department> all = new ArrayList<>(repository.findAll());
        all.sort(Comparator.comparing(Department::getCode));
        Map<Long, DepartmentTreeNode> nodes = new LinkedHashMap<>();
        for (Department d : all) nodes.put(d.getId(), DepartmentTreeNode.of(d, counts.getOrDefault(d.getId(), 0L)));
        List<DepartmentTreeNode> roots = new ArrayList<>();
        for (Department d : all) {
            DepartmentTreeNode node = nodes.get(d.getId());
            if (d.getParent() == null) roots.add(node);
            else nodes.get(d.getParent().getId()).children().add(node);
        }
        return roots;
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        String code = request.code().trim().toUpperCase();
        if (repository.existsByCodeIgnoreCase(code)) throw new ConflictException("Mã phòng ban đã tồn tại");
        Department department = new Department();
        apply(department, request, code);
        return DepartmentResponse.from(repository.save(department), 0);
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department department = get(id);
        String code = request.code().trim().toUpperCase();
        if (repository.existsByCodeIgnoreCaseAndIdNot(code, id)) throw new ConflictException("Mã phòng ban đã tồn tại");
        apply(department, request, code);
        DepartmentResponse response = DepartmentResponse.from(repository.saveAndFlush(department),
                users.countActiveByDepartment().getOrDefault(id, 0L));
        // Nhân viên của phòng luôn thuộc công ty của phòng
        if (department.getCompany() != null) users.moveDepartmentToCompany(id, department.getCompany());
        return response;
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        if (repository.existsByParentId(id)) {
            throw new BadRequestException("Phòng ban còn phòng con, hãy chuyển hoặc xóa phòng con trước");
        }
        if (users.existsByDepartmentId(id)) {
            throw new BadRequestException("Phòng ban còn nhân viên, hãy điều chuyển nhân viên sang phòng khác trước");
        }
        if (decisions.existsByOldDepartmentIdOrNewDepartmentId(id, id)) {
            throw new BadRequestException("Phòng ban đã có trong quyết định nhân sự (lịch sử điều chuyển) nên không xóa được");
        }
        positions.clearDepartment(id);
        repository.deleteById(id);
    }

    /** Id của phòng và mọi phòng con, cháu… (dùng cho phạm vi dữ liệu của trưởng phòng). */
    @Transactional(readOnly = true)
    public Set<Long> withDescendants(Set<Long> rootIds) {
        Set<Long> result = new HashSet<>(rootIds);
        List<Department> all = repository.findAll();
        boolean added = true;
        while (added) {
            added = false;
            for (Department d : all) {
                if (d.getParent() != null && result.contains(d.getParent().getId()) && result.add(d.getId())) {
                    added = true;
                }
            }
        }
        return result;
    }

    public Department get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phòng ban có id " + id));
    }

    private void apply(Department department, DepartmentRequest request, String code) {
        Department parent = null;
        if (request.parentId() != null) {
            parent = get(request.parentId());
            // Phòng cha không được là chính nó hoặc một phòng con / cháu của nó (sẽ tạo vòng)
            for (Department p = parent; p != null; p = p.getParent()) {
                if (department.getId() != null && p.getId().equals(department.getId())) {
                    throw new BadRequestException("Phòng cha không được là chính phòng này hoặc phòng con của nó");
                }
            }
        }
        User manager = null;
        if (request.managerId() != null) {
            manager = users.findById(request.managerId())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + request.managerId()));
            if (manager.getStatus() == EmployeeStatus.RESIGNED) {
                throw new BadRequestException("Không thể chọn nhân viên đã nghỉ việc làm trưởng phòng");
            }
            // Trưởng phòng phải thuộc chính phòng này: tạo phòng trước, thêm nhân viên vào, rồi mới gán trưởng phòng
            if (department.getId() == null || manager.getDepartment() == null
                    || !manager.getDepartment().getId().equals(department.getId())) {
                throw new BadRequestException("Trưởng phòng phải là nhân viên thuộc phòng " + request.name().trim()
                        + ". Hãy chuyển nhân viên vào phòng trước rồi chọn làm trưởng phòng");
            }
        }
        department.setCode(code);
        department.setName(request.name().trim());
        department.setDescription(Texts.trimToNull(request.description()));
        department.setParent(parent);
        department.setManager(manager);
        department.setCompany(request.companyId() == null ? null : companies.findById(request.companyId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy công ty có id " + request.companyId())));

    }
}
