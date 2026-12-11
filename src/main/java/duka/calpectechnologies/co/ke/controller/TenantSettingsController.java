package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.TenantSettingsRequest;
import duka.calpectechnologies.co.ke.dto.TenantSettingsResponse;
import duka.calpectechnologies.co.ke.service.TenantSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
public class TenantSettingsController {
    
    private final TenantSettingsService tenantSettingsService;
    
    public TenantSettingsController(TenantSettingsService tenantSettingsService) {
        this.tenantSettingsService = tenantSettingsService;
    }
    
    @GetMapping
    @PreAuthorize("hasPermission(null, 'settings:view')")
    public ResponseEntity<TenantSettingsResponse> getCurrentSettings() {
        return ResponseEntity.ok(tenantSettingsService.getCurrentTenantSettings());
    }
    
    @PutMapping
    @PreAuthorize("hasPermission(null, 'settings:edit')")
    public ResponseEntity<TenantSettingsResponse> updateSettings(@Valid @RequestBody TenantSettingsRequest request) {
        return ResponseEntity.ok(tenantSettingsService.updateSettings(request));
    }
}
