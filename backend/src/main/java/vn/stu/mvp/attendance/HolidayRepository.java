package vn.stu.mvp.attendance;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    Page<Holiday> findByHolidayDateBetween(LocalDate from, LocalDate to, Pageable pageable);

    List<Holiday> findByHolidayDateBetweenOrderByHolidayDate(LocalDate from, LocalDate to);

    boolean existsByHolidayDate(LocalDate date);

    boolean existsByHolidayDateAndIdNot(LocalDate date, Long id);
}
