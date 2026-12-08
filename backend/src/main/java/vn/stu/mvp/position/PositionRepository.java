package vn.stu.mvp.position;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PositionRepository extends JpaRepository<Position, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("""
            select p from Position p
            where (:departmentId is null or p.department.id = :departmentId)
              and (lower(p.name) like :kw escape '!' or lower(p.code) like :kw escape '!')""")
    Page<Position> search(@Param("kw") String keywordPattern, @Param("departmentId") Long departmentId,
                          Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Position p set p.department = null where p.department.id = :departmentId")
    void clearDepartment(@Param("departmentId") Long departmentId);
}
