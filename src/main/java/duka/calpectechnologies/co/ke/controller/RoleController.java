package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.AssignRolesRequest;
import duka.calpectechnologies.co.ke.dto.RoleRequest;
import duka.calpectechnologies.co.ke.dto.RoleResponse;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.RoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'roles:view')")
    public ResponseEntity<List<RoleResponse>> getAllRoles() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(roleService.getAllRoles(tenantId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'roles:view')")
    public ResponseEntity<RoleResponse> getRole(@PathVariable Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(roleService.getRole(id, tenantId));
    }

    @PostMapping
    @PreAuthorize("hasPermission(null, 'roles:create')")
    public ResponseEntity<RoleResponse> createRole(@Valid @RequestBody RoleRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        RoleResponse response = roleService.createRole(request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'roles:edit')")
    public ResponseEntity<RoleResponse> updateRole(
            @PathVariable Long id,
            @Valid @RequestBody RoleRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(roleService.updateRole(id, request, tenantId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'roles:delete')")
    public ResponseEntity<Void> deleteRole(@PathVariable Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        roleService.deleteRole(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/assign")
    @PreAuthorize("hasPermission(null, 'users:edit')")
    public ResponseEntity<Void> assignRoles(
            @Valid @RequestBody AssignRolesRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long assignedBy = (Long) authentication.getPrincipal();
        roleService.assignRolesToUser(request.getUserId(), request.getRoleIds(), tenantId, assignedBy);
        return ResponseEntity.ok().build();
    }
}
