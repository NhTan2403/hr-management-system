package vn.stu.mvp.company;

import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.user.UserRepository;

@Service
public class CompanyService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "address", "createdAt");

    private final CompanyRepository repository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    public CompanyService(CompanyRepository repository, UserRepository userRepository,
                          DepartmentRepository departmentRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CompanyResponse> findAll(String keyword, Pageable pageable) {
        return PageResponse.from(repository.search(Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE)).map(CompanyResponse::from));
    }

    @Transactional(readOnly = true)
    public CompanyResponse findById(Long id) {
        return CompanyResponse.from(get(id));
    }

    @Transactional
    public CompanyResponse create(CompanyRequest request) {
        Company company = new Company();
        apply(company, request);
        return CompanyResponse.from(repository.save(company));
    }

    @Transactional
    public CompanyResponse update(Long id, CompanyRequest request) {
        Company company = get(id);
        apply(company, request);
        return CompanyResponse.from(repository.saveAndFlush(company));
    }

    /** Xóa công ty không xóa người dùng: họ chỉ không còn thuộc công ty nào. */
    @Transactional
    public void delete(Long id) {
        get(id);
        userRepository.clearCompany(id);
        departmentRepository.clearCompany(id);
        repository.deleteById(id);
    }

    private Company get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy công ty có id " + id));
    }

    private void apply(Company company, CompanyRequest request) {
        company.setName(request.name().trim());
        company.setDescription(Texts.trimToNull(request.description()));
        company.setAddress(Texts.trimToNull(request.address()));
        company.setLogo(Texts.trimToNull(request.logo()));
    }
}
