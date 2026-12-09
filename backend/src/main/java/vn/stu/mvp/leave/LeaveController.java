package vn.stu.mvp.leave;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.leave.LeaveDtos.BalanceResponse;
import vn.stu.mvp.leave.LeaveDtos.BalanceUpdateRequest;
import vn.stu.mvp.leave.LeaveDtos.DaysPreview;
import vn.stu.mvp.leave.LeaveDtos.LeaveCreateRequest;
import vn.stu.mvp.leave.LeaveDtos.LeaveResponse;
import vn.stu.mvp.leave.LeaveDtos.MySummary;
import vn.stu.mvp.leave.LeaveDtos.ReviewRequest;
import vn.stu.mvp.leave.LeaveDtos.TeamLeave;
import vn.stu.mvp.security.JwtService;

/**
 * /api/me/leaves, /api/me/leave-balance: mọi tài khoản đã đăng nhập, chỉ dữ liệu của chính mình.
 * /api/leaves: người duyệt (Phòng nhân sự: tất cả; Trưởng phòng: phòng mình). /api/leave-balances: Phòng nhân sự.
 */
@RestController
public class LeaveController {

    private final LeaveService service;
    private final LeaveBalanceService balances;

    public LeaveController(LeaveService service, LeaveBalanceService balances) {
        this.service = service;
        this.balances = balances;
    }

    @GetMapping("/api/me/leaves")
    public PageResponse<LeaveResponse> mine(@AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.mine(JwtService.userId(jwt), pageable);
    }

    @GetMapping("/api/me/leaves/summary")
    public MySummary mySummary(@AuthenticationPrincipal Jwt jwt) {
        return service.mySummary(JwtService.userId(jwt));
    }

    @GetMapping("/api/me/leaves/preview")
    public DaysPreview preview(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return service.preview(startDate, endDate);
    }

    @GetMapping("/api/me/leaves/team")
    public List<TeamLeave> team(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return service.teamCalendar(JwtService.userId(jwt), month == null ? YearMonth.from(ContractService.today()) : month);
    }

    @PostMapping("/api/me/leaves")
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LeaveCreateRequest request) {
        return service.create(JwtService.userId(jwt), request);
    }

    @DeleteMapping("/api/me/leaves/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.cancel(JwtService.userId(jwt), id);
    }

    @GetMapping("/api/me/leave-balance")
    public BalanceResponse myBalance(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Integer year) {
        return balances.mine(JwtService.userId(jwt), year);
    }

    // ----- Người duyệt -----

    @GetMapping("/api/leaves")
    public PageResponse<LeaveResponse> findAll(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LeaveRequest.Status status,
            @RequestParam(required = false) LeaveRequest.Type type,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(new LeaveService.Filter(status, type, keyword, departmentId, from, to),
                JwtService.userId(jwt), pageable);
    }

    /** Lịch nghỉ: đơn chờ duyệt và đã duyệt trong tháng (quyền như xem chi tiết đơn). */
    @GetMapping("/api/leaves/calendar")
    public List<LeaveResponse> calendar(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                        @RequestParam(required = false) Long departmentId) {
        return service.calendar(month == null ? YearMonth.from(ContractService.today()) : month, departmentId,
                JwtService.userId(jwt));
    }

    @GetMapping("/api/leaves/{id:\\d+}")
    public LeaveResponse findById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.findById(id, JwtService.userId(jwt));
    }

    @PutMapping("/api/leaves/{id}/approve")
    public LeaveResponse approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                 @Valid @RequestBody(required = false) ReviewRequest request) {
        return service.review(id, JwtService.userId(jwt), true, request == null ? null : request.note());
    }

    @PutMapping("/api/leaves/{id}/reject")
    public LeaveResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                @Valid @RequestBody(required = false) ReviewRequest request) {
        return service.review(id, JwtService.userId(jwt), false, request == null ? null : request.note());
    }

    // ----- Quỹ phép (Phòng nhân sự) -----

    @GetMapping("/api/leave-balances")
    public PageResponse<BalanceResponse> balances(@RequestParam(required = false) Integer year,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return balances.findAll(year, keyword, departmentId, pageable);
    }

    @PutMapping("/api/leave-balances/{id}")
    public BalanceResponse updateBalance(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody BalanceUpdateRequest request) {
        return balances.update(id, request, JwtService.userId(jwt));
    }
}
