package vn.stu.mvp.position;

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
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.user.UserRepository;

@Service
public class PositionService {

    private static final Set<String> SORTABLE = Set.of("id", "code", "name", "minSalary", "maxSalary", "createdAt");

    private final PositionRepository repository;
    private final DepartmentRepository departments;
    private final UserRepository users;

    private final vn.stu.mvp.decision.CareerDecisionRepository decisions;
    private final vn.stu.mvp.contract.ContractRepository contracts;

    public PositionService(PositionRepository repository, DepartmentRepository departments, UserRepository users,
                           vn.stu.mvp.decision.CareerDecisionRepository decisions, vn.stu.mvp.contract.ContractRepository contracts) {
        this.decisions = decisions;
        this.contracts = contracts;
        this.repository = repository;
        this.departments = departments;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<PositionResponse> findAll(String keyword, Long departmentId, Pageable pageable) {
        Map<Long, Long> counts = users.countActiveByPosition();
        return PageResponse.from(repository.search(Texts.likePattern(keyword), departmentId,
                        Sorts.only(pageable, SORTABLE))
                .map(p -> PositionResponse.from(p, counts.getOrDefault(p.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public PositionResponse findById(Long id) {
        return PositionResponse.from(get(id), users.countActiveByPosition().getOrDefault(id, 0L));
    }

    @Transactional
    public PositionResponse create(PositionRequest request) {
        String code = request.code().trim().toUpperCase();
        if (repository.existsByCodeIgnoreCase(code)) throw new ConflictException("Mã vị trí đã tồn tại");
        Position position = new Position();
        apply(position, request, code);
        return PositionResponse.from(repository.save(position), 0);
    }

    @Transactional
    public PositionResponse update(Long id, PositionRequest request) {
        Position position = get(id);
        String code = request.code().trim().toUpperCase();
        if (repository.existsByCodeIgnoreCaseAndIdNot(code, id)) throw new ConflictException("Mã vị trí đã tồn tại");
        apply(position, request, code);
        return PositionResponse.from(repository.saveAndFlush(position),
                users.countActiveByPosition().getOrDefault(id, 0L));
    }

    /** Không xóa vị trí đang có người giữ (kể cả người đã nghỉ việc: lịch sử hồ sơ vẫn trỏ tới). */
    @Transactional
    public void delete(Long id) {
        get(id);
        if (users.existsByPositionId(id)) {
            throw new BadRequestException("Vị trí đang được gán cho nhân viên, hãy chuyển họ sang vị trí khác trước");
        }
        if (contracts.existsByPositionId(id) || decisions.existsByOldPositionIdOrNewPositionId(id, id)) {
            throw new BadRequestException("Vị trí đã có trong hợp đồng hoặc quyết định nhân sự nên không xóa được; hãy sửa tên nếu cần");
        }
        repository.deleteById(id);
    }

    public Position get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vị trí có id " + id));
    }

    private void apply(Position position, PositionRequest request, String code) {
        if (request.minSalary() != null && request.maxSalary() != null && request.minSalary() > request.maxSalary()) {
            throw new BadRequestException("Lương tối thiểu phải nhỏ hơn hoặc bằng lương tối đa");
        }
        position.setCode(code);
        position.setName(request.name().trim());
        position.setDescription(Texts.trimToNull(request.description()));
        position.setMinSalary(request.minSalary());
        position.setMaxSalary(request.maxSalary());
        position.setDepartment(request.departmentId() == null ? null : departments.findById(request.departmentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phòng ban có id " + request.departmentId())));
    }
}
