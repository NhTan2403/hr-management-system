package vn.stu.mvp.attendance;

import jakarta.validation.Valid;
import java.time.YearMonth;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.attendance.AttendanceDtos.CreateRequest;
import vn.stu.mvp.attendance.AttendanceDtos.DayRecord;
import vn.stu.mvp.attendance.AttendanceDtos.MyMonth;
import vn.stu.mvp.attendance.AttendanceDtos.Timesheet;
import vn.stu.mvp.attendance.AttendanceDtos.UpdateRequest;
import vn.stu.mvp.security.JwtService;

/** /api/me/attendance: chấm công của chính mình. /api/attendances: bảng công (HR toàn bộ, Trưởng phòng phòng mình). */
@RestController
public class AttendanceController {

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/api/me/attendance")
    public MyMonth mine(@AuthenticationPrincipal Jwt jwt,
                        @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return service.myMonth(JwtService.userId(jwt), month);
    }

    @PostMapping("/api/me/attendance/check-in")
    public DayRecord checkIn(@AuthenticationPrincipal Jwt jwt) {
        return service.checkIn(JwtService.userId(jwt));
    }

    @PostMapping("/api/me/attendance/check-out")
    public DayRecord checkOut(@AuthenticationPrincipal Jwt jwt) {
        return service.checkOut(JwtService.userId(jwt));
    }

    @GetMapping("/api/attendances")
    public Timesheet timesheet(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.timesheet(new AttendanceService.Filter(month, keyword, departmentId), JwtService.userId(jwt), pageable);
    }

    @GetMapping("/api/attendances/export")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Long departmentId) {
        YearMonth m = month == null ? YearMonth.from(service.today()) : month;
        byte[] body = service.export(new AttendanceService.Filter(m, keyword, departmentId), JwtService.userId(jwt));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("bang-cong-" + m + ".xlsx").build().toString())
                .body(body);
    }

    @PostMapping("/api/attendances")
    @ResponseStatus(HttpStatus.CREATED)
    public DayRecord create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRequest request) {
        return service.create(request, JwtService.userId(jwt));
    }

    @PutMapping("/api/attendances/{id}")
    public DayRecord update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                            @Valid @RequestBody UpdateRequest request) {
        return service.update(id, request, JwtService.userId(jwt));
    }
}
