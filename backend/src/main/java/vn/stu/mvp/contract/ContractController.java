package vn.stu.mvp.contract;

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
import vn.stu.mvp.security.JwtService;

@RestController
public class ContractController {

    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @GetMapping("/api/contracts")
    public PageResponse<ContractResponse> findAll(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ContractService.View view,
            @RequestParam(required = false) ContractType type,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(new ContractService.Filter(keyword, view, type, userId, departmentId), pageable);
    }

    @GetMapping("/api/contracts/stats")
    public ContractService.Stats stats() {
        return service.stats();
    }

    @GetMapping("/api/contracts/uncovered")
    public PageResponse<ContractService.Uncovered> uncovered(
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.uncovered(pageable);
    }

    @GetMapping("/api/contracts/{id:\\d+}")
    public ContractResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping("/api/contracts")
    @ResponseStatus(HttpStatus.CREATED)
    public ContractResponse create(@Valid @RequestBody ContractRequest request) {
        return service.create(request);
    }

    @PutMapping("/api/contracts/{id:\\d+}")
    public ContractResponse update(@PathVariable Long id, @Valid @RequestBody ContractRequest request) {
        return service.update(id, request);
    }

    @PutMapping("/api/contracts/{id:\\d+}/activate")
    public ContractResponse activate(@PathVariable Long id,
                                     @RequestBody(required = false) ContractActionRequests.Activate request) {
        return service.activate(id, request);
    }

    @PutMapping("/api/contracts/{id:\\d+}/terminate")
    public ContractResponse terminate(@PathVariable Long id,
                                      @Valid @RequestBody ContractActionRequests.Terminate request) {
        return service.terminate(id, request);
    }

    @DeleteMapping("/api/contracts/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /** Hợp đồng của tôi (chỉ cần đăng nhập). */
    @GetMapping("/api/me/contracts")
    public List<ContractResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(JwtService.userId(jwt));
    }
}
