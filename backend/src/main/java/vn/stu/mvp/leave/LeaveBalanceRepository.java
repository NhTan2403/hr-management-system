package vn.stu.mvp.leave;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long>, JpaSpecificationExecutor<LeaveBalance> {

    Optional<LeaveBalance> findByUserIdAndYear(Long userId, int year);

    @Query("select b.user.id from LeaveBalance b where b.year = :year")
    List<Long> userIdsWithBalance(@Param("year") int year);

    @Modifying
    @Query("delete from LeaveBalance b where b.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
