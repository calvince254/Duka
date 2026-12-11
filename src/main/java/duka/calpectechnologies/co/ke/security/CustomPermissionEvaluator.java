package duka.calpectechnologies.co.ke.security;

import duka.calpectechnologies.co.ke.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.io.Serializable;

@Component
@RequiredArgsConstructor
public class CustomPermissionEvaluator implements PermissionEvaluator {

    private final PermissionService permissionService;

    @Override
    public boolean hasPermission(Authentication authentication, Object targetDomainObject, Object permission) {
        if (authentication == null || permission == null) {
            return false;
        }

        String permissionKey = permission.toString();

        // Platform admins are evaluated against their assigned platform roles.
        boolean platform = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_PLATFORM_ADMIN".equals(authority.getAuthority()));
        if (platform) {
            Long platformAdminId = extractUserId(authentication);
            return platformAdminId != null
                    && permissionService.isPlatformPermission(permissionKey)
                    && permissionService.hasPlatformPermission(platformAdminId, permissionKey);
        }

        // Extract user ID and tenant ID from authentication
        Long userId = extractUserId(authentication);
        Long tenantId = TenantContext.getCurrentTenant();

        if (userId == null || tenantId == null) {
            return false;
        }

        // Business roles can only carry tenant-scope permissions.
        return permissionService.isTenantPermission(permissionKey)
                && permissionService.hasPermission(userId, tenantId, permissionKey);
    }

    @Override
    public boolean hasPermission(Authentication authentication, Serializable targetId, String targetType, Object permission) {
        return hasPermission(authentication, null, permission);
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication.getPrincipal() instanceof Long) {
            return (Long) authentication.getPrincipal();
        }
        return null;
    }
}
