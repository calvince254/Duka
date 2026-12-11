package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.RefundRequest;
import duka.calpectechnologies.co.ke.dto.RefundResponse;
import duka.calpectechnologies.co.ke.dto.SaleRequest;
import duka.calpectechnologies.co.ke.dto.SaleResponse;
import duka.calpectechnologies.co.ke.entity.Sale;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.SaleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SaleController {

    private final SaleService saleService;

    @PostMapping
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<SaleResponse> createSale(
            @Valid @RequestBody SaleRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long userId = (Long) authentication.getPrincipal();
        SaleResponse response = saleService.createSale(request, userId, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<Page<SaleResponse>> getAllSales(
            @RequestParam(required = false) Sale.SaleStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(saleService.searchSales(tenantId, status, search, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<SaleResponse> getSale(@PathVariable Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(saleService.getSale(id, tenantId));
    }

    @GetMapping("/summary/today")
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<SaleService.SalesSummary> getTodaySummary() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(saleService.getTodaySummary(tenantId));
    }

    @PostMapping("/refund")
    @PreAuthorize("hasPermission(null, 'sales:refund')")
    public ResponseEntity<RefundResponse> processRefund(
            @Valid @RequestBody RefundRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long processedBy = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(saleService.processRefund(request, processedBy, tenantId));
    }
}
