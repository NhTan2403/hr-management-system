package vn.stu.mvp.employee;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeCode(String employeeCode);
    boolean existsByEmployeeCodeAndIdNot(String employeeCode, Long id);

    @Query("""
            select e from Employee e
            where lower(e.employeeCode) like :kw escape '!' or lower(e.fullName) like :kw escape '!'
               or lower(e.email) like :kw escape '!' or lower(e.department) like :kw escape '!'
               or lower(coalesce(e.position, '')) like :kw escape '!'""")
    Page<Employee> search(@Param("kw") String keywordPattern, Pageable pageable);

    /** Số nhân viên theo phòng ban, đông nhất trước. */
    @Query("select e.department as name, count(e) as total from Employee e group by e.department order by count(e) desc, e.department")
    List<DepartmentCount> countByDepartment();

    interface DepartmentCount {
        String getName();
        long getTotal();
    }
}
