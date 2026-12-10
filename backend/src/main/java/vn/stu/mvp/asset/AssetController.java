package vn.stu.mvp.asset;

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
import vn.stu.mvp.asset.AssetDtos.AssetRequest;
import vn.stu.mvp.asset.AssetDtos.AssetResponse;
import vn.stu.mvp.asset.AssetDtos.AssignRequest;
import vn.stu.mvp.asset.AssetDtos.AssignmentResponse;
import vn.stu.mvp.asset.AssetDtos.ReturnRequest;
import vn.stu.mvp.asset.AssetDtos.Summary;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.security.JwtService;

/** /api/assets: Phòng nhân sự quản lý, cấp, thu hồi. /api/me/assets: tài sản tôi đã / đang giữ. */
@RestController
public class AssetController {

    private final AssetService service;

    public AssetController(AssetService service) {
        this.service = service;
    }

    @GetMapping("/api/assets")
    public PageResponse<AssetResponse> findAll(@RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) String category, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @PageableDefault(size = 15, sort = "code", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.findAll(new AssetService.Filter(status, category, keyword, userId), pageable);
    }

    /** Quyền như xem chi tiết (GET /api/assets/{id}). */
    @GetMapping("/api/assets/summary")
    public Summary summary() {
        return service.summary();
    }

    /** Lịch sử tài sản của một nhân viên (tab hồ sơ). Quyền như xem chi tiết. */
    @GetMapping("/api/assets/assignments")
    public List<AssignmentResponse> ofUser(@RequestParam Long userId) {
        return service.ofUser(userId);
    }

    @GetMapping("/api/assets/{id:\\d+}")
    public AssetResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/api/assets/{id}/history")
    public List<AssignmentResponse> history(@PathVariable Long id) {
        return service.history(id);
    }

    @PostMapping("/api/assets")
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse create(@Valid @RequestBody AssetRequest request) {
        return service.create(request);
    }

    @PutMapping("/api/assets/{id}")
    public AssetResponse update(@PathVariable Long id, @Valid @RequestBody AssetRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/assets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PostMapping("/api/assets/{id}/assign")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse assign(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return service.assign(id, request, JwtService.userId(jwt));
    }

    @PutMapping("/api/assets/{id}/return")
    public AssignmentResponse giveBack(@PathVariable Long id, @Valid @RequestBody ReturnRequest request) {
        return service.giveBack(id, request);
    }

    @GetMapping("/api/me/assets")
    public List<AssignmentResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.ofUser(JwtService.userId(jwt));
    }
}
