package vn.stu.mvp.attendance;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lịch làm việc: thứ Hai – thứ Sáu, trừ ngày lễ trong danh mục.
 * Dùng chung cho chấm công (công chuẩn, ngày được chấm) và nghỉ phép (số ngày làm việc của đơn).
 */
@Service
public class WorkCalendar {

    private final HolidayRepository holidays;

    public WorkCalendar(HolidayRepository holidays) {
        this.holidays = holidays;
    }

    public static boolean isWeekend(LocalDate date) {
        DayOfWeek d = date.getDayOfWeek();
        return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY;
    }

    /** Ngày lễ trong khoảng (gồm cả hai đầu), theo ngày → tên. */
    @Transactional(readOnly = true)
    public Map<LocalDate, String> holidays(LocalDate from, LocalDate to) {
        return holidays.findByHolidayDateBetweenOrderByHolidayDate(from, to).stream()
                .collect(Collectors.toMap(Holiday::getHolidayDate, Holiday::getName, (a, b) -> a, TreeMap::new));
    }

    @Transactional(readOnly = true)
    public boolean isWorkingDay(LocalDate date) {
        return !isWeekend(date) && !holidays.existsByHolidayDate(date);
    }

    /** Số ngày làm việc trong khoảng (gồm cả hai đầu). */
    @Transactional(readOnly = true)
    public int workingDays(LocalDate from, LocalDate to) {
        return byYear(from, to).values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Số ngày làm việc trong khoảng, tách theo năm (đơn nghỉ vắt qua năm mới trừ phép của từng năm). */
    @Transactional(readOnly = true)
    public Map<Integer, Integer> byYear(LocalDate from, LocalDate to) {
        Set<LocalDate> off = holidays(from, to).keySet();
        Map<Integer, Integer> result = new TreeMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (!isWeekend(d) && !off.contains(d)) result.merge(d.getYear(), 1, Integer::sum);
        }
        return result;
    }

    /** Ngày công chuẩn của tháng: số ngày làm việc trong tháng. */
    @Transactional(readOnly = true)
    public int standardDays(YearMonth month) {
        return workingDays(month.atDay(1), month.atEndOfMonth());
    }
}
