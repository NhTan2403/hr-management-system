package vn.stu.mvp.user;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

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
