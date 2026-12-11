package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PermissionDto;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    /**
     * Permission catalog for the caller's scope, grouped by module.
     * Platform admins see platform keys; tenant users see business keys.
     */
    @GetMapping("/permissions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, List<PermissionDto>>> getAllPermissions(Authentication authentication) {
        PermissionScope scope = isPlatformAdmin(authentication)
                ? PermissionScope.PLATFORM
                : PermissionScope.TENANT;
        return ResponseEntity.ok(permissionService.getPermissionsGroupedByModule(scope));
    }

    /**
     * Current caller's effective permissions - used by clients to drive the UI.
     */
    @GetMapping("/me/permissions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Set<String>> getMyPermissions(Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            Long platformAdminId = (Long) authentication.getPrincipal();
            return ResponseEntity.ok(permissionService.getPlatformAdminPermissions(platformAdminId));
        }
        Long userId = (Long) authentication.getPrincipal();
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(permissionService.getUserPermissions(userId, tenantId));
    }

    private boolean isPlatformAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_PLATFORM_ADMIN"::equals);
    }
}