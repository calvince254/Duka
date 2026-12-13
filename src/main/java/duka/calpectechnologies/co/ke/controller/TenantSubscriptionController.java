package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PaymentRequestCreateRequest;
import duka.calpectechnologies.co.ke.dto.PaymentRequestResponse;
import duka.calpectechnologies.co.ke.dto.TenantSubscriptionResponse;
import duka.calpectechnologies.co.ke.dto.TenantSubscriptionStatusResponse;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.TenantSubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tenant-subscription")
@RequiredArgsConstructor
public class TenantSubscriptionController {

    private final TenantSubscriptionService tenantSubscriptionService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'settings:view')")
    public ResponseEntity<TenantSubscriptionResponse> getOverview() {
        return ResponseEntity.ok(
                tenantSubscriptionService.getOverview(TenantContext.getCurrentTenant()));
    }

    @GetMapping("/status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TenantSubscriptionStatusResponse> getStatus() {
        return ResponseEntity.ok(
                tenantSubscriptionService.getStatus(TenantContext.getCurrentTenant()));
    }

    @PostMapping("/requests")
    @PreAuthorize("hasPermission(null, 'settings:edit')")
    public ResponseEntity<PaymentRequestResponse> createRequest(
            @Valid @RequestBody PaymentRequestCreateRequest request,
            Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(tenantSubscriptionService.createRequest(
                TenantContext.getCurrentTenant(), userId, request));
    }

    @PostMapping("/settle")
    @PreAuthorize("hasPermission(null, 'settings:edit')")
    public ResponseEntity<PaymentRequestResponse> settleAccrued(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(tenantSubscriptionService.settleAccrued(
                TenantContext.getCurrentTenant(), userId));
    }
}
