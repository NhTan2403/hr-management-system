package vn.stu.mvp.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DependentRepository extends JpaRepository<Dependent, Long> {

    List<Dependent> findByUserIdOrderByIdAsc(Long userId);

    /** Số người phụ thuộc đăng ký giảm trừ gia cảnh của từng người: [userId, số người]. */
    @Query("select d.user.id, count(d) from Dependent d where d.taxDeduction = true and d.user.id in :userIds group by d.user.id")
    List<Object[]> countTaxDeductionRows(@Param("userIds") java.util.Collection<Long> userIds);

    default java.util.Map<Long, Long> countTaxDeduction(java.util.Collection<Long> userIds) {
        java.util.Map<Long, Long> map = new java.util.HashMap<>();
        if (userIds.isEmpty()) return map;
        for (Object[] r : countTaxDeductionRows(userIds)) map.put((Long) r[0], (Long) r[1]);
        return map;
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Dependent x where x.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
