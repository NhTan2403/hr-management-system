package vn.stu.mvp.decision;

import jakarta.validation.Valid;
import java.util.List;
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
import vn.stu.mvp.decision.DecisionDtos.DecisionRequest;
import vn.stu.mvp.decision.DecisionDtos.DecisionResponse;
import vn.stu.mvp.decision.DecisionDtos.ReviewRequest;
import vn.stu.mvp.decision.DecisionDtos.SalaryPoint;
import vn.stu.mvp.decision.DecisionDtos.Stats;
import vn.stu.mvp.security.JwtService;

/**
 * /api/decisions: Trưởng phòng (phòng mình) và Phòng nhân sự xem, đề xuất; Phòng nhân sự duyệt / từ chối.
 * /api/me/decisions: nhân viên xem quyết định về mình, tự đề xuất, rút đề xuất do mình lập.
 */
@RestController
public class DecisionController {

    private final DecisionService service;

    public DecisionController(DecisionService service) {
        this.service = service;
    }

    @GetMapping("/api/decisions")
    public PageResponse<DecisionResponse> findAll(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) DecisionStatus status, @RequestParam(required = false) DecisionType type,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long userId,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(new DecisionService.Filter(status, type, keyword, departmentId, userId), JwtService.userId(jwt), pageable);
    }

    /** Quyền như xem chi tiết (GET /api/decisions/{id}). */
    @GetMapping("/api/decisions/stats")
    public Stats stats(@AuthenticationPrincipal Jwt jwt) {
        return service.stats(JwtService.userId(jwt));
    }

    @GetMapping("/api/decisions/{id:\\d+}")
    public DecisionResponse findById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.findById(id, JwtService.userId(jwt));
    }

    @PostMapping("/api/decisions")
    @ResponseStatus(HttpStatus.CREATED)
    public DecisionResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DecisionRequest request) {
        return service.create(request, JwtService.userId(jwt), false);
    }

    @PutMapping("/api/decisions/{id}/approve")
    public DecisionResponse approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @Valid @RequestBody(required = false) ReviewRequest request) {
        return service.approve(id, JwtService.userId(jwt), request == null ? null : request.note());
    }

    @PutMapping("/api/decisions/{id}/reject")
    public DecisionResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody(required = false) ReviewRequest request) {
        return service.reject(id, JwtService.userId(jwt), request == null ? null : request.note());
    }

    /** Lịch sử lương của một nhân viên (quyền xem mục hồ sơ; chỉ Phòng nhân sự thấy lương người khác). */
    @GetMapping("/api/users/{id}/salary-history")
    public List<SalaryPoint> salaryHistory(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.salaryHistory(id, JwtService.userId(jwt));
    }

    @GetMapping("/api/me/decisions")
    public List<DecisionResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(JwtService.userId(jwt));
    }

    @PostMapping("/api/me/decisions")
    @ResponseStatus(HttpStatus.CREATED)
    public DecisionResponse propose(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DecisionRequest request) {
        return service.create(request, JwtService.userId(jwt), true);
    }

    @DeleteMapping("/api/me/decisions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.withdraw(id, JwtService.userId(jwt));
    }

    @GetMapping("/api/me/salary-history")
    public List<SalaryPoint> mySalaryHistory(@AuthenticationPrincipal Jwt jwt) {
        Long me = JwtService.userId(jwt);
        return service.salaryHistory(me, me);
    }
}
