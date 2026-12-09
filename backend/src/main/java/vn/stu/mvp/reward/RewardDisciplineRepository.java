package vn.stu.mvp.reward;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RewardDisciplineRepository extends JpaRepository<RewardDiscipline, Long>, JpaSpecificationExecutor<RewardDiscipline> {

    List<RewardDiscipline> findByUserIdOrderByDecisionDateDescIdDesc(Long userId);

    /** Tổng tiền theo người và loại cho một tháng lương: [userId, kind, sum]. */
    @Query("""
            select r.user.id, r.kind, sum(r.amount) from RewardDiscipline r
            where r.payrollMonth = :month and r.user.id in :userIds and r.amount > 0
            group by r.user.id, r.kind""")
    List<Object[]> sumByUserAndKind(@Param("month") String month, @Param("userIds") Collection<Long> userIds);

    @Modifying
    @Query("delete from RewardDiscipline r where r.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("update RewardDiscipline r set r.createdBy = null where r.createdBy.id = :userId")
    void clearCreatedBy(@Param("userId") Long userId);
}
