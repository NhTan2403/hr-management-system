package vn.stu.mvp.reward;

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
import vn.stu.mvp.reward.RewardDtos.RewardRequest;
import vn.stu.mvp.reward.RewardDtos.RewardResponse;
import vn.stu.mvp.reward.RewardDtos.Summary;
import vn.stu.mvp.security.JwtService;

/** /api/rewards: Phòng nhân sự. /api/me/rewards: khen thưởng / vi phạm của chính mình. */
@RestController
public class RewardController {

    private final RewardService service;

    public RewardController(RewardService service) {
        this.service = service;
    }

    @GetMapping("/api/rewards")
    public PageResponse<RewardResponse> findAll(@RequestParam(required = false) RewardKind kind,
            @RequestParam(required = false) String payrollMonth, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long userId,
            @PageableDefault(size = 15, sort = "decisionDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(new RewardService.Filter(kind, payrollMonth, keyword, departmentId, userId), pageable);
    }

    /** Quyền như xem chi tiết (GET /api/rewards/{id}). */
    @GetMapping("/api/rewards/summary")
    public Summary summary(@RequestParam(required = false) RewardKind kind, @RequestParam(required = false) String payrollMonth,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long userId) {
        return service.summary(new RewardService.Filter(kind, payrollMonth, keyword, departmentId, userId));
    }

    @GetMapping("/api/rewards/{id:\\d+}")
    public RewardResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping("/api/rewards")
    @ResponseStatus(HttpStatus.CREATED)
    public RewardResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RewardRequest request) {
        return service.create(request, JwtService.userId(jwt));
    }

    @PutMapping("/api/rewards/{id}")
    public RewardResponse update(@PathVariable Long id, @Valid @RequestBody RewardRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/rewards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/api/me/rewards")
    public List<RewardResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(JwtService.userId(jwt));
    }
}
