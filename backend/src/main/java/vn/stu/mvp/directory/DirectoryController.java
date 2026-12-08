package vn.stu.mvp.directory;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/** Danh bạ nhân viên đang làm việc: chỉ thông tin liên lạc, không có lương hay giấy tờ. */
@RestController
public class DirectoryController {

    private static final Set<String> SORTABLE = Set.of("name", "employeeCode");

    public record Entry(Long id, String employeeCode, String name, String email, String phone, String avatar,
                        Ref department, Ref position) {
        static Entry from(User u) {
            return new Entry(u.getId(), u.getEmployeeCode(), u.getName(), u.getEmail(), u.getPhone(), u.getAvatar(),
                    u.getDepartment() == null ? null : new Ref(u.getDepartment().getId(), u.getDepartment().getName()),
                    u.getPosition() == null ? null : new Ref(u.getPosition().getId(), u.getPosition().getName()));
        }
    }

    private final UserRepository users;
    private final DepartmentService departments;

    public DirectoryController(UserRepository users, DepartmentService departments) {
        this.users = users;
        this.departments = departments;
    }

    @GetMapping("/api/directory")
    @Transactional(readOnly = true)
    public PageResponse<Entry> directory(@RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Long departmentId,
                                         @PageableDefault(size = 12, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        String kw = Texts.likePattern(keyword);
        Set<Long> departmentIds = departmentId == null ? null : departments.withDescendants(Set.of(departmentId));
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            and.add(cb.notEqual(root.get("status"), EmployeeStatus.RESIGNED));
            and.add(cb.isNotNull(root.get("employeeCode")));
            and.add(cb.or(cb.like(cb.lower(root.get("name")), kw, '!'), cb.like(cb.lower(root.get("email")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), kw, '!')));
            if (departmentIds != null) and.add(root.get("department").get("id").in(departmentIds));
            return cb.and(and.toArray(Predicate[]::new));
        };
        return PageResponse.from(users.findAll(spec, Sorts.only(pageable, SORTABLE)).map(Entry::from));
    }
}
