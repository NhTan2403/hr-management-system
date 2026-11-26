package vn.stu.mvp.leave;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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
import vn.stu.mvp.leave.LeaveDtos.LeaveCreateRequest;
import vn.stu.mvp.leave.LeaveDtos.LeaveResponse;
import vn.stu.mvp.leave.LeaveDtos.MySummary;
import vn.stu.mvp.leave.LeaveDtos.ReviewRequest;
import vn.stu.mvp.security.JwtService;

/**
 * /api/me/leaves: mọi tài khoản đã đăng nhập, chỉ trên đơn của chính mình.
 * /api/leaves: người duyệt, được phân quyền động như các module khác.
 */
@RestController
public class LeaveController {

    private final LeaveService service;

    public LeaveController(LeaveService service) {
        this.service = service;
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

    @GetMapping("/api/leaves")
    public PageResponse<LeaveResponse> findAll(
            @RequestParam(required = false) LeaveRequest.Status status,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(status, keyword, pageable);
    }

    @GetMapping("/api/leaves/{id}")
    public LeaveResponse findById(@PathVariable Long id) {
        return service.findById(id);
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
}
