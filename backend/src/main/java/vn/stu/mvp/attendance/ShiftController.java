package vn.stu.mvp.attendance;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.attendance.ShiftDtos.HolidayRequest;
import vn.stu.mvp.attendance.ShiftDtos.HolidayResponse;
import vn.stu.mvp.attendance.ShiftDtos.ShiftRequest;
import vn.stu.mvp.attendance.ShiftDtos.ShiftResponse;
import vn.stu.mvp.common.PageResponse;

/** Danh mục ca làm việc (/api/shifts) và ngày lễ (/api/holidays). */
@RestController
public class ShiftController {

    private final ShiftService shifts;
    private final HolidayService holidays;

    public ShiftController(ShiftService shifts, HolidayService holidays) {
        this.shifts = shifts;
        this.holidays = holidays;
    }

    @GetMapping("/api/shifts")
    public PageResponse<ShiftResponse> findShifts(@RequestParam(required = false) String keyword,
            @PageableDefault(size = 20, sort = "startTime") Pageable pageable) {
        return shifts.findAll(keyword, pageable);
    }

    @GetMapping("/api/shifts/{id}")
    public ShiftResponse findShift(@PathVariable Long id) {
        return shifts.findById(id);
    }

    @PostMapping("/api/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse createShift(@Valid @RequestBody ShiftRequest request) {
        return shifts.create(request);
    }

    @PutMapping("/api/shifts/{id}")
    public ShiftResponse updateShift(@PathVariable Long id, @Valid @RequestBody ShiftRequest request) {
        return shifts.update(id, request);
    }

    @DeleteMapping("/api/shifts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShift(@PathVariable Long id) {
        shifts.delete(id);
    }

    @GetMapping("/api/holidays")
    public PageResponse<HolidayResponse> findHolidays(@RequestParam(required = false) Integer year,
            @PageableDefault(size = 50, sort = "holidayDate", direction = Sort.Direction.ASC) Pageable pageable) {
        return holidays.findAll(year, pageable);
    }

    @GetMapping("/api/holidays/{id}")
    public HolidayResponse findHoliday(@PathVariable Long id) {
        return holidays.findById(id);
    }

    @PostMapping("/api/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    public HolidayResponse createHoliday(@Valid @RequestBody HolidayRequest request) {
        return holidays.create(request);
    }

    @PutMapping("/api/holidays/{id}")
    public HolidayResponse updateHoliday(@PathVariable Long id, @Valid @RequestBody HolidayRequest request) {
        return holidays.update(id, request);
    }

    @DeleteMapping("/api/holidays/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHoliday(@PathVariable Long id) {
        holidays.delete(id);
    }
}
