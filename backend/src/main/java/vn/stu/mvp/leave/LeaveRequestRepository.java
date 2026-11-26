package vn.stu.mvp.leave;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    Page<LeaveRequest> findByUserId(Long userId, Pageable pageable);

    long countByStatus(LeaveRequest.Status status);

    long countByUserIdAndStatus(Long userId, LeaveRequest.Status status);

    /** Danh sách cho người duyệt: lọc theo trạng thái (null = tất cả) và tên/email người gửi. */
    @Query("""
            select l from LeaveRequest l join l.user u
            where (:status is null or l.status = :status)
              and (lower(u.name) like :kw escape '!' or lower(u.email) like :kw escape '!')""")
    Page<LeaveRequest> search(@Param("status") LeaveRequest.Status status,
                              @Param("kw") String keywordPattern, Pageable pageable);

    /** Có đơn đang chờ hoặc đã duyệt nào trùng khoảng ngày không? */
    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.user.id = :userId and l.status <> vn.stu.mvp.leave.LeaveRequest.Status.REJECTED
              and l.startDate <= :end and l.endDate >= :start""")
    boolean overlaps(@Param("userId") Long userId, @Param("start") java.time.LocalDate start,
                     @Param("end") java.time.LocalDate end);

    @Modifying
    @Query("delete from LeaveRequest l where l.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("update LeaveRequest l set l.reviewedBy = null where l.reviewedBy.id = :userId")
    void clearReviewer(@Param("userId") Long userId);
}
