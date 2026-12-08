package vn.stu.mvp.department;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByParentId(Long parentId);

    List<Department> findByManagerId(Long managerId);

    @Query("""
            select d from Department d
            where lower(d.name) like :kw escape '!' or lower(d.code) like :kw escape '!'""")
    Page<Department> search(@Param("kw") String keywordPattern, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Department d set d.manager = null where d.manager.id = :userId")
    void clearManager(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Department d set d.company = null where d.company.id = :companyId")
    void clearCompany(@Param("companyId") Long companyId);
}
