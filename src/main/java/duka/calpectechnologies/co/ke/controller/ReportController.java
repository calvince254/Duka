package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.ProfitReportResponse;
import duka.calpectechnologies.co.ke.dto.ReportResponse;
import duka.calpectechnologies.co.ke.service.ProfitReportService;
import duka.calpectechnologies.co.ke.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;
    private final ProfitReportService profitReportService;

    public ReportController(ReportService reportService, ProfitReportService profitReportService) {
        this.reportService = reportService;
        this.profitReportService = profitReportService;
    }

    @GetMapping
    @PreAuthorize("hasPermission(null, 'reports:view')")
    public ResponseEntity<ReportResponse> getReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.getReport(from, to));
    }

    @GetMapping("/profit")
    @PreAuthorize("hasPermission(null, 'reports:view')")
    public ResponseEntity<ProfitReportResponse> getProfitReport(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<Long> productIds) {
        return ResponseEntity.ok(profitReportService.getProfitReport(month, from, to, productIds));
    }

    @GetMapping("/profit/products")
    @PreAuthorize("hasPermission(null, 'reports:view')")
    public ResponseEntity<List<ProfitReportResponse.ProductOption>> searchProfitProducts(
            @RequestParam(required = false, defaultValue = "") String q) {
        return ResponseEntity.ok(profitReportService.searchProducts(q));
    }
}
