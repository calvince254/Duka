package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.ReceiptFooterRequest;
import duka.calpectechnologies.co.ke.dto.SubscriptionRequest;
import duka.calpectechnologies.co.ke.dto.SubscriptionResponse;
import duka.calpectechnologies.co.ke.dto.TenantRegistrationRequest;
import duka.calpectechnologies.co.ke.dto.TenantRegistrationResponse;
import duka.calpectechnologies.co.ke.dto.TenantResponse;
import duka.calpectechnologies.co.ke.dto.TenantSettingsResponse;
import duka.calpectechnologies.co.ke.service.PlatformAdminService;
import duka.calpectechnologies.co.ke.service.SubscriptionService;
import duka.calpectechnologies.co.ke.service.TenantService;
import duka.calpectechnologies.co.ke.service.TenantSettingsService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/platform")
public class PlatformAdminController {
    
    private final PlatformAdminService platformAdminService;
    private final SubscriptionService subscriptionService;
    private final TenantService tenantService;
    private final TenantSettingsService tenantSettingsService;
    
    public PlatformAdminController(PlatformAdminService platformAdminService,
                                    SubscriptionService subscriptionService,
                                    TenantService tenantService,
                                    TenantSettingsService tenantSettingsService) {
        this.platformAdminService = platformAdminService;
        this.subscriptionService = subscriptionService;
        this.tenantService = tenantService;
        this.tenantSettingsService = tenantSettingsService;
    }
    
    // Tenant Management
    
    @PostMapping("/tenants")
    @PreAuthorize("hasPermission(null, 'platform:tenants:create')")
    public ResponseEntity<TenantRegistrationResponse> createTenant(
            @Valid @RequestBody TenantRegistrationRequest request) {
        TenantRegistrationResponse response = tenantService.registerTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @GetMapping("/tenants")
    @PreAuthorize("hasPermission(null, 'platform:tenants:view')")
    public ResponseEntity<Page<TenantResponse>> getAllTenants(Pageable pageable) {
        return ResponseEntity.ok(platformAdminService.getAllTenants(pageable));
    }
    
    @GetMapping("/tenants/search")
    @PreAuthorize("hasPermission(null, 'platform:tenants:view')")
    public ResponseEntity<Page<TenantResponse>> searchTenants(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            Pageable pageable) {
        return ResponseEntity.ok(platformAdminService.searchTenants(search, active, pageable));
    }
    
    @GetMapping("/tenants/{id}")
    @PreAuthorize("hasPermission(null, 'platform:tenants:view')")
    public ResponseEntity<TenantResponse> getTenantById(@PathVariable Long id) {
        return ResponseEntity.ok(platformAdminService.getTenantById(id));
    }
    
    @PostMapping("/tenants/{id}/activate")
    @PreAuthorize("hasPermission(null, 'platform:tenants:edit')")
    public ResponseEntity<TenantResponse> activateTenant(@PathVariable Long id) {
        return ResponseEntity.ok(platformAdminService.activateTenant(id));
    }
    
    @PostMapping("/tenants/{id}/deactivate")
    @PreAuthorize("hasPermission(null, 'platform:tenants:edit')")
    public ResponseEntity<TenantResponse> deactivateTenant(@PathVariable Long id) {
        return ResponseEntity.ok(platformAdminService.deactivateTenant(id));
    }
    
    @DeleteMapping("/tenants/{id}")
    @PreAuthorize("hasPermission(null, 'platform:tenants:delete')")
    public ResponseEntity<Void> deleteTenant(@PathVariable Long id) {
        platformAdminService.deleteTenant(id);
        return ResponseEntity.noContent().build();
    }
    
    @PutMapping("/tenants/{id}/receipt-footer")
    @PreAuthorize("hasPermission(null, 'platform:tenants:edit')")
    public ResponseEntity<TenantSettingsResponse> updateReceiptFooter(
            @PathVariable Long id,
            @Valid @RequestBody ReceiptFooterRequest request) {
        return ResponseEntity.ok(tenantSettingsService.updateReceiptFooter(id, request.receiptFooter()));
    }
    
    // Subscription Management
    
    @GetMapping("/subscriptions")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:view')")
    public ResponseEntity<Page<SubscriptionResponse>> getAllSubscriptions(Pageable pageable) {
        return ResponseEntity.ok(platformAdminService.getAllSubscriptions(pageable));
    }
    
    @GetMapping("/subscriptions/{id}")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:view')")
    public ResponseEntity<SubscriptionResponse> getSubscriptionById(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionById(id));
    }
    
    @GetMapping("/subscriptions/tenant/{tenantId}")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:view')")
    public ResponseEntity<SubscriptionResponse> getSubscriptionByTenantId(@PathVariable Long tenantId) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionByTenantId(tenantId));
    }
    
    @PostMapping("/subscriptions")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<SubscriptionResponse> createSubscription(@Valid @RequestBody SubscriptionRequest request) {
        return ResponseEntity.ok(subscriptionService.createSubscription(request));
    }
    
    @PutMapping("/subscriptions/{id}")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<SubscriptionResponse> updateSubscription(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionRequest request) {
        return ResponseEntity.ok(subscriptionService.updateSubscription(id, request));
    }
    
    @PostMapping("/subscriptions/{id}/activate")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<SubscriptionResponse> activateSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.activateSubscription(id));
    }
    
    @PostMapping("/subscriptions/{id}/suspend")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<SubscriptionResponse> suspendSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.suspendSubscription(id));
    }
    
    @PostMapping("/subscriptions/{id}/cancel")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.cancelSubscription(id));
    }
    
    // Platform Statistics
    
    @GetMapping("/stats")
    @PreAuthorize("hasPermission(null, 'platform:dashboard:view')")
    public ResponseEntity<Map<String, Object>> getPlatformStats() {
        return ResponseEntity.ok(platformAdminService.getPlatformStats());
    }
    
    // Scheduled Task Endpoints (can be called by cron or admin)
    
    @PostMapping("/tasks/process-expired-subscriptions")
    @PreAuthorize("hasPermission(null, 'platform:subscriptions:manage')")
    public ResponseEntity<Map<String, Object>> processExpiredSubscriptions() {
        int count = subscriptionService.processExpiredSubscriptions();
        return ResponseEntity.ok(Map.of("processedCount", count));
    }
}
