package vn.stu.mvp.payroll;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PayslipRepository extends JpaRepository<Payslip, Long>, JpaSpecificationExecutor<Payslip> {

    List<Payslip> findByPeriodId(Long periodId);

    long countByPeriodId(Long periodId);

    /** Phiếu lương của một người ở các kỳ đã chốt, mới nhất trước. */
    @Query("""
            select s from Payslip s join fetch s.period p
            where s.user.id = :userId and p.status = vn.stu.mvp.payroll.PayrollStatus.LOCKED
            order by p.year desc, p.month desc""")
    List<Payslip> findLockedByUser(@Param("userId") Long userId);

    /** Tổng của một kỳ: số người, tổng thu nhập, bảo hiểm, thuế, thực lĩnh. */
    @Query("""
            select count(s), coalesce(sum(s.grossSalary + s.bonus - s.penalty), 0), coalesce(sum(s.insurance), 0),
                   coalesce(sum(s.personalIncomeTax), 0), coalesce(sum(s.netSalary), 0)
            from Payslip s where s.period.id = :periodId""")
    List<Object[]> totals(@Param("periodId") Long periodId);

    boolean existsByUserId(Long userId);

    @Modifying
    @Query("delete from Payslip s where s.period.id = :periodId")
    void deleteByPeriodId(@Param("periodId") Long periodId);

    @Modifying
    @Query("delete from Payslip s where s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    Page<Payslip> findByPeriodId(Long periodId, Pageable pageable);
}
