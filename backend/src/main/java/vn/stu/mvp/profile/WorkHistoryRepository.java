package vn.stu.mvp.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkHistoryRepository extends JpaRepository<WorkHistory, Long> {

    List<WorkHistory> findByUserIdOrderByIdAsc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WorkHistory x where x.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
