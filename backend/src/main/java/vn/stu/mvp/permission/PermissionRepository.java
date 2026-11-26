package vn.stu.mvp.permission;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    boolean existsByApiPathAndMethod(String apiPath, String method);

    boolean existsByApiPathAndMethodAndIdNot(String apiPath, String method, Long id);

    @Query("""
            select p from Permission p
            where lower(p.name) like :kw escape '!' or lower(p.apiPath) like :kw escape '!'
               or lower(p.module) like :kw escape '!'""")
    Page<Permission> search(@Param("kw") String keywordPattern, Pageable pageable);

    /** Gỡ quyền khỏi mọi vai trò trước khi xóa quyền. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from permission_role where permission_id = :id", nativeQuery = true)
    void detachFromRoles(@Param("id") Long id);
}
