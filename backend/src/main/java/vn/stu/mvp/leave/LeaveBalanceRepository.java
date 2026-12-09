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

    /**
     * Quỹ phép của tài khoản hệ thống (không mã nhân viên, không phòng ban) chưa dùng ngày nào và không có đơn phép năm:
     * do bản đầu tiên của 2.5.0 tạo nhầm, dọn khi khởi động.
     */
    @Modifying
    @Query("""
            delete from LeaveBalance b where b.usedDays = 0
              and b.user.id in (select u.id from User u where u.employeeCode is null and u.department is null)
              and not exists (select 1 from LeaveRequest l where l.user.id = b.user.id
                              and l.type = vn.stu.mvp.leave.LeaveRequest.Type.ANNUAL)""")
    int deleteUnusedOfSystemAccounts();

    @Modifying
    @Query("delete from LeaveBalance b where b.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
