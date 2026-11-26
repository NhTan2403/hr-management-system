package vn.stu.mvp.role;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    @Query("""
            select r from Role r
            where lower(r.name) like :kw escape '!' or lower(coalesce(r.description, '')) like :kw escape '!'""")
    Page<Role> search(@Param("kw") String keywordPattern, Pageable pageable);

    /** Vai trò của một người dùng kèm sẵn danh sách quyền (1 câu truy vấn, dùng khi kiểm tra quyền). */
    @Query("select distinct r from User u join u.roles r left join fetch r.permissions where u.id = :userId")
    List<Role> findByUserIdWithPermissions(@Param("userId") Long userId);

    /** Gỡ vai trò khỏi mọi người dùng trước khi xóa vai trò. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from user_role where role_id = :id", nativeQuery = true)
    void detachFromUsers(@Param("id") Long id);
}
