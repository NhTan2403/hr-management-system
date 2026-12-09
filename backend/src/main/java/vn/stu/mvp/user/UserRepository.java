package vn.stu.mvp.user;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    boolean existsByEmployeeCodeIgnoreCaseAndIdNot(String employeeCode, Long id);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByPositionId(Long positionId);

    @Query("select u.department.id, count(u) from User u where u.department is not null and u.status <> vn.stu.mvp.user.EmployeeStatus.RESIGNED group by u.department.id")
    List<Object[]> countActiveByDepartmentRows();

    @Query("select u.position.id, count(u) from User u where u.position is not null and u.status <> vn.stu.mvp.user.EmployeeStatus.RESIGNED group by u.position.id")
    List<Object[]> countActiveByPositionRows();

    /** Số nhân viên chưa nghỉ việc theo phòng ban: id phòng → số người. */
    default Map<Long, Long> countActiveByDepartment() {
        return toMap(countActiveByDepartmentRows());
    }

    /** Số nhân viên chưa nghỉ việc theo vị trí: id vị trí → số người. */
    default Map<Long, Long> countActiveByPosition() {
        return toMap(countActiveByPositionRows());
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] r : rows) map.put((Long) r[0], (Long) r[1]);
        return map;
    }

    long countByStatusNot(EmployeeStatus status);

    java.util.List<User> findByStatusNot(EmployeeStatus status);

    long countByShiftId(Long shiftId);

    java.util.List<User> findByDepartmentIdAndStatusNot(Long departmentId, EmployeeStatus status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.company = :company where u.department.id = :departmentId")
    void moveDepartmentToCompany(@Param("departmentId") Long departmentId, @Param("company") vn.stu.mvp.company.Company company);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.manager = null where u.manager.id = :managerId")
    void clearManager(@Param("managerId") Long managerId);


    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("""
            select u from User u
            where lower(u.name) like :kw escape '!' or lower(u.email) like :kw escape '!'""")
    Page<User> search(@Param("kw") String keywordPattern, Pageable pageable);

    @Query("""
            select u from User u
            where u.company.id = :companyId
              and (lower(u.name) like :kw escape '!' or lower(u.email) like :kw escape '!')""")
    Page<User> searchInCompany(@Param("kw") String keywordPattern, @Param("companyId") Long companyId,
                               Pageable pageable);

    @Query("select count(u) from User u join u.roles r where r.name = :roleName")
    long countByRoleName(@Param("roleName") String roleName);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.company = null where u.company.id = :companyId")
    void clearCompany(@Param("companyId") Long companyId);
}
