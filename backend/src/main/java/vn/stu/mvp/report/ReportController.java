package vn.stu.mvp.report;

import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.report.ReportDtos.ExpiringContract;
import vn.stu.mvp.report.ReportDtos.Headcount;
import vn.stu.mvp.report.ReportDtos.Lateness;
import vn.stu.mvp.report.ReportDtos.PayrollCost;
import vn.stu.mvp.report.ReportDtos.Turnover;

/** /api/reports/**: Phòng nhân sự, Quản trị viên. Mọi báo cáo xuất được Excel qua /api/reports/{tên}/export. */
@RestController
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    private static int year(Integer year) {
        return year == null ? ContractService.today().getYear() : year;
    }

    @GetMapping("/api/reports/payroll-cost")
    public PayrollCost payrollCost(@RequestParam(required = false) Integer year,
                                   @RequestParam(defaultValue = "department") String groupBy) {
        return service.payrollCost(year(year), groupBy);
    }

    @GetMapping("/api/reports/headcount")
    public Headcount headcount() {
        return service.headcount();
    }

    @GetMapping("/api/reports/turnover")
    public Turnover turnover(@RequestParam(required = false) Integer year) {
        return service.turnover(year(year));
    }

    @GetMapping("/api/reports/contracts-expiring")
    public List<ExpiringContract> expiring(@RequestParam(defaultValue = "60") int days) {
        return service.expiringContracts(days);
    }

    @GetMapping("/api/reports/lateness")
    public Lateness lateness(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return service.lateness(month == null ? YearMonth.from(ContractService.today()) : month);
    }

    @GetMapping("/api/reports/{name}/export")
    public ResponseEntity<byte[]> export(@PathVariable String name, @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "department") String groupBy, @RequestParam(required = false) Integer days,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        byte[] body = service.export(name, year, groupBy, days, month);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("bao-cao-" + name + ".xlsx").build().toString())
                .body(body);
    }
}
