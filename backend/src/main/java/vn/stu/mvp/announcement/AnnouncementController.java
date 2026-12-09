package vn.stu.mvp.announcement;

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
import vn.stu.mvp.announcement.AnnouncementDtos.AnnouncementRequest;
import vn.stu.mvp.announcement.AnnouncementDtos.AnnouncementResponse;
import vn.stu.mvp.announcement.AnnouncementDtos.Reads;
import vn.stu.mvp.announcement.AnnouncementDtos.Status;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.security.JwtService;

/** /api/announcements: Phòng nhân sự quản lý. /api/me/announcements: mọi người xem bài đã công bố, xác nhận đã đọc. */
@RestController
public class AnnouncementController {

    private final AnnouncementService service;

    public AnnouncementController(AnnouncementService service) {
        this.service = service;
    }

    @GetMapping("/api/announcements")
    public PageResponse<AnnouncementResponse> findAll(@RequestParam(required = false) AnnouncementCategory category,
            @RequestParam(required = false) Status status, @RequestParam(required = false) String keyword,
            @PageableDefault(size = 15, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(new AnnouncementService.Filter(category, status, keyword), pageable);
    }

    @GetMapping("/api/announcements/{id}")
    public AnnouncementResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/api/announcements/{id}/reads")
    public Reads readers(@PathVariable Long id) {
        return service.readers(id);
    }

    @PostMapping("/api/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AnnouncementRequest request) {
        return service.create(request, JwtService.userId(jwt));
    }

    @PutMapping("/api/announcements/{id}")
    public AnnouncementResponse update(@PathVariable Long id, @Valid @RequestBody AnnouncementRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/api/me/announcements")
    public List<AnnouncementResponse> mine(@AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(required = false) AnnouncementCategory category) {
        return service.published(JwtService.userId(jwt), category);
    }

    @GetMapping("/api/me/announcements/{id}")
    public AnnouncementResponse mineOne(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.publishedOne(JwtService.userId(jwt), id);
    }

    @PostMapping("/api/me/announcements/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.markRead(JwtService.userId(jwt), id);
    }
}
