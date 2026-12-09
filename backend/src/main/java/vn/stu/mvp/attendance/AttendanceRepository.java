package vn.stu.mvp.attendance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByUserIdAndWorkDate(Long userId, LocalDate workDate);

    List<Attendance> findByUserIdAndWorkDateBetweenOrderByWorkDate(Long userId, LocalDate from, LocalDate to);

    @Query("select a from Attendance a where a.user.id in :userIds and a.workDate between :from and :to")
    List<Attendance> findForUsers(@Param("userIds") Collection<Long> userIds, @Param("from") LocalDate from,
                                  @Param("to") LocalDate to);

    boolean existsByShiftId(Long shiftId);

    long countByWorkDateAndCheckInIsNotNull(LocalDate workDate);

    long countByWorkDateAndLateMinutesGreaterThan(LocalDate workDate, int minutes);

    @Modifying
    @Query("delete from Attendance a where a.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
