package vn.stu.mvp.leave;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    Page<LeaveRequest> findByUserId(Long userId, Pageable pageable);

    long countByStatus(LeaveRequest.Status status);

    long countByUserIdAndStatus(Long userId, LeaveRequest.Status status);

    /** Có đơn đang chờ hoặc đã duyệt nào trùng khoảng ngày không? */
    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.user.id = :userId and l.status <> vn.stu.mvp.leave.LeaveRequest.Status.REJECTED
              and l.startDate <= :end and l.endDate >= :start""")
    boolean overlaps(@Param("userId") Long userId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    /** Đơn của một người theo loại và trạng thái, có ngày rơi vào khoảng [from, to]. */
    @Query("""
            select l from LeaveRequest l
            where l.user.id = :userId and l.type = :type and l.status in :statuses
              and l.startDate <= :to and l.endDate >= :from""")
    List<LeaveRequest> findInRange(@Param("userId") Long userId, @Param("type") LeaveRequest.Type type,
                                   @Param("statuses") Collection<LeaveRequest.Status> statuses,
                                   @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Đơn đã duyệt của nhiều người trong khoảng ngày (bảng công, lịch nghỉ). */
    @Query("""
            select l from LeaveRequest l join fetch l.user
            where l.user.id in :userIds and l.status = vn.stu.mvp.leave.LeaveRequest.Status.APPROVED
              and l.startDate <= :to and l.endDate >= :from""")
    List<LeaveRequest> findApproved(@Param("userIds") Collection<Long> userIds, @Param("from") LocalDate from,
                                    @Param("to") LocalDate to);

    List<LeaveRequest> findByUserIdAndStatus(Long userId, LeaveRequest.Status status);

    List<LeaveRequest> findByWorkingDaysIsNull();

    @Query("""
            select count(l) from LeaveRequest l
            where l.status = vn.stu.mvp.leave.LeaveRequest.Status.APPROVED and l.startDate <= :day and l.endDate >= :day""")
    long countOnLeave(@Param("day") LocalDate day);

    @Modifying
    @Query("delete from LeaveRequest l where l.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("update LeaveRequest l set l.reviewedBy = null where l.reviewedBy.id = :userId")
    void clearReviewer(@Param("userId") Long userId);
}
