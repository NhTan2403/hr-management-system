package vn.stu.mvp.payroll;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import vn.stu.mvp.payroll.PayrollDtos.CreateRequest;
import vn.stu.mvp.payroll.PayrollDtos.PayslipResponse;
import vn.stu.mvp.payroll.PayrollDtos.PeriodResponse;
import vn.stu.mvp.security.JwtService;

/** /api/payroll-periods: Phòng nhân sự. /api/me/payslips: phiếu lương của chính mình (kỳ đã chốt). */
@RestController
public class PayrollController {

    private final PayrollService service;

    public PayrollController(PayrollService service) {
        this.service = service;
    }

    @GetMapping("/api/payroll-periods")
    public PageResponse<PeriodResponse> findAll(@RequestParam(required = false) Integer year,
                                                @PageableDefault(size = 12) Pageable pageable) {
        return service.findAll(year, pageable);
    }

    @GetMapping("/api/payroll-periods/{id:\\d+}")
    public PeriodResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping("/api/payroll-periods")
    @ResponseStatus(HttpStatus.CREATED)
    public PeriodResponse create(@Valid @RequestBody CreateRequest request) {
        return service.create(request);
    }

    @PutMapping("/api/payroll-periods/{id}/recalculate")
    public PeriodResponse recalculate(@PathVariable Long id) {
        return service.recalculate(id);
    }

    @PutMapping("/api/payroll-periods/{id}/lock")
    public PeriodResponse lock(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.lock(id, JwtService.userId(jwt));
    }

    @DeleteMapping("/api/payroll-periods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/api/payroll-periods/{id}/payslips")
    public PageResponse<PayslipResponse> payslips(@PathVariable Long id, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long departmentId, @PageableDefault(size = 20) Pageable pageable) {
        return service.payslips(id, keyword, departmentId, pageable);
    }

    @GetMapping("/api/payroll-periods/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        PeriodResponse p = service.findById(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("bang-luong-%d-%02d.xlsx".formatted(p.year(), p.month())).build().toString())
                .body(service.export(id));
    }

    @GetMapping("/api/me/payslips")
    public List<PayslipResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(JwtService.userId(jwt));
    }
}
