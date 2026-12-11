package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PackageMutationResponse;
import duka.calpectechnologies.co.ke.dto.PaymentRequestResponse;
import duka.calpectechnologies.co.ke.dto.SubscriptionPackageRequest;
import duka.calpectechnologies.co.ke.dto.SubscriptionPackageResponse;
import duka.calpectechnologies.co.ke.dto.TenantLicenseResponse;
import duka.calpectechnologies.co.ke.dto.TenantPackageUpdateRequest;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import duka.calpectechnologies.co.ke.service.SubscriptionPackageService;
import duka.calpectechnologies.co.ke.service.TenantSubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformSubscriptionAdminController {

    private final SubscriptionPackageService packageService;
    private final TenantSubscriptionService tenantSubscriptionService;

    @GetMapping("/packages")
    @PreAuthorize("hasPermission(null, 'platform:packages:view')")
    public ResponseEntity<List<SubscriptionPackageResponse>> listPackages() {
        return ResponseEntity.ok(packageService.listAll());
    }

    @PostMapping("/packages")
    @PreAuthorize("hasPermission(null, 'platform:packages:manage')")
    public ResponseEntity<SubscriptionPackageResponse> createPackage(
            @Valid @RequestBody SubscriptionPackageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(packageService.create(request));
    }

    @PutMapping("/packages/{id}")
    @PreAuthorize("hasPermission(null, 'platform:packages:manage')")
    public ResponseEntity<SubscriptionPackageResponse> updatePackage(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionPackageRequest request) {
        return ResponseEntity.ok(packageService.update(id, request));
    }

    @PostMapping("/packages/{id}/toggle")
    @PreAuthorize("hasPermission(null, 'platform:packages:manage')")
    public ResponseEntity<SubscriptionPackageResponse> togglePackage(@PathVariable Long id) {
        return ResponseEntity.ok(packageService.toggleActive(id));
    }

    @PostMapping("/packages/{id}/deactivate")
    @PreAuthorize("hasPermission(null, 'platform:packages:manage')")
    public ResponseEntity<PackageMutationResponse> deactivatePackage(
            @PathVariable Long id,
            @RequestBody(required = false) DeactivateRequest body) {
        return ResponseEntity.ok(packageService.deactivate(
                id, body != null ? body.replacementPackageId() : null));
    }

    @DeleteMapping("/packages/{id}")
    @PreAuthorize("hasPermission(null, 'platform:packages:manage')")
    public ResponseEntity<PackageMutationResponse> deletePackage(
            @PathVariable Long id,
            @RequestParam(required = false) Long replacementPackageId) {
        return ResponseEntity.ok(packageService.delete(id, replacementPackageId));
    }

    @GetMapping("/tenant-packages")
    @PreAuthorize("hasPermission(null, 'platform:licenses:view')")
    public ResponseEntity<List<TenantLicenseResponse>> listTenantLicenses() {
        return ResponseEntity.ok(tenantSubscriptionService.listTenantLicenses());
    }

    @PutMapping("/tenants/{tenantId}/subscription")
    @PreAuthorize("hasPermission(null, 'platform:licenses:manage')")
    public ResponseEntity<TenantLicenseResponse> assignTenantPackage(
            @PathVariable Long tenantId,
            @Valid @RequestBody TenantPackageUpdateRequest request) {
        return ResponseEntity.ok(
                tenantSubscriptionService.assignTenantPackage(tenantId, request));
    }

    @GetMapping("/subscription-requests")
    @PreAuthorize("hasPermission(null, 'platform:payments:view')")
    public ResponseEntity<List<PaymentRequestResponse>> listRequests(
            @RequestParam(required = false) SubscriptionPaymentRequest.RequestStatus status) {
        return ResponseEntity.ok(tenantSubscriptionService.listRequests(status));
    }

    @PostMapping("/subscription-requests/{id}/approve")
    @PreAuthorize("hasPermission(null, 'platform:payments:review')")
    public ResponseEntity<PaymentRequestResponse> approveRequest(
            @PathVariable Long id, Authentication authentication) {
        Long adminUserId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(tenantSubscriptionService.approve(id, adminUserId));
    }

    @PostMapping("/subscription-requests/{id}/reject")
    @PreAuthorize("hasPermission(null, 'platform:payments:review')")
    public ResponseEntity<PaymentRequestResponse> rejectRequest(
            @PathVariable Long id,
            @RequestBody(required = false) RejectRequest body,
            Authentication authentication) {
        Long adminUserId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(tenantSubscriptionService.reject(
                id, adminUserId, body != null ? body.note() : null));
    }

    public record RejectRequest(String note) {}

    public record DeactivateRequest(Long replacementPackageId) {}
}
