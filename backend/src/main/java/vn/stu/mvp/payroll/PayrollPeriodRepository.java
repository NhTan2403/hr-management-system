package vn.stu.mvp.payroll;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PayrollPeriodRepository extends JpaRepository<PayrollPeriod, Long> {

    boolean existsByYearAndMonth(int year, int month);

    Optional<PayrollPeriod> findByYearAndMonth(int year, int month);

    @Query("select p from PayrollPeriod p where (:year is null or p.year = :year)")
    Page<PayrollPeriod> search(@Param("year") Integer year, Pageable pageable);

    @Modifying
    @Query("update PayrollPeriod p set p.lockedBy = null where p.lockedBy.id = :userId")
    void clearLockedBy(@Param("userId") Long userId);
}
