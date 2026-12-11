package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PermissionDto;
import duka.calpectechnologies.co.ke.dto.PlatformAdminCreateRequest;
import duka.calpectechnologies.co.ke.dto.PlatformAdminResponse;
import duka.calpectechnologies.co.ke.dto.PlatformAdminRolesRequest;
import duka.calpectechnologies.co.ke.dto.PlatformRoleRequest;
import duka.calpectechnologies.co.ke.dto.PlatformRoleResponse;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.service.PermissionService;
import duka.calpectechnologies.co.ke.service.PlatformRoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformRoleAdminController {

    private final PlatformRoleService platformRoleService;
    private final PermissionService permissionService;

    /**
     * Platform permission catalog for the roles screen, grouped by module.
     */
    @GetMapping("/permissions")
    @PreAuthorize("hasPermission(null, 'platform:roles:view')")
    public ResponseEntity<Map<String, List<PermissionDto>>> permissionCatalog() {
        return ResponseEntity.ok(
                permissionService.getPermissionsGroupedByModule(PermissionScope.PLATFORM));
    }

    // ---------- Roles ----------

    @GetMapping("/roles")
    @PreAuthorize("hasPermission(null, 'platform:roles:view') or hasPermission(null, 'platform:admins:view') or hasPermission(null, 'platform:admins:create') or hasPermission(null, 'platform:admins:edit')")
    public ResponseEntity<List<PlatformRoleResponse>> listRoles() {
        return ResponseEntity.ok(platformRoleService.listRoles());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasPermission(null, 'platform:roles:create')")
    public ResponseEntity<PlatformRoleResponse> createRole(
            @Valid @RequestBody PlatformRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(platformRoleService.createRole(request));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasPermission(null, 'platform:roles:edit')")
    public ResponseEntity<PlatformRoleResponse> updateRole(
            @PathVariable Long id, @Valid @RequestBody PlatformRoleRequest request) {
        return ResponseEntity.ok(platformRoleService.updateRole(id, request));
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasPermission(null, 'platform:roles:delete')")
    public ResponseEntity<Void> deleteRole(@PathVariable Long id) {
        platformRoleService.deleteRole(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Platform admins ----------

    @GetMapping("/admins")
    @PreAuthorize("hasPermission(null, 'platform:admins:view')")
    public ResponseEntity<List<PlatformAdminResponse>> listAdmins() {
        return ResponseEntity.ok(platformRoleService.listAdmins());
    }

    @PostMapping("/admins")
    @PreAuthorize("hasPermission(null, 'platform:admins:create')")
    public ResponseEntity<PlatformAdminResponse> createAdmin(
            @Valid @RequestBody PlatformAdminCreateRequest request,
            Authentication authentication) {
        Long createdBy = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(platformRoleService.createAdmin(request, createdBy));
    }

    @PutMapping("/admins/{id}/roles")
    @PreAuthorize("hasPermission(null, 'platform:admins:edit')")
    public ResponseEntity<PlatformAdminResponse> assignAdminRoles(
            @PathVariable Long id,
            @Valid @RequestBody PlatformAdminRolesRequest request,
            Authentication authentication) {
        Long assignedBy = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(
                platformRoleService.assignRoles(id, request.getRoleIds(), assignedBy));
    }
}