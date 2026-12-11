package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.CreateStaffRequest;
import duka.calpectechnologies.co.ke.dto.CreateStaffResponse;
import duka.calpectechnologies.co.ke.dto.TenantUserResponse;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.RoleService;
import duka.calpectechnologies.co.ke.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class UserManagementController {

    private final UserService userService;
    private final RoleService roleService;

    @GetMapping("/users")
    @PreAuthorize("hasPermission(null, 'users:view')")
    public ResponseEntity<List<TenantUserResponse>> listUsers() {
        return ResponseEntity.ok(userService.getAllUsers(TenantContext.getCurrentTenant()));
    }

    @PostMapping("/staff")
    @PreAuthorize("hasPermission(null, 'users:create')")
    public ResponseEntity<CreateStaffResponse> createStaff(@Valid @RequestBody CreateStaffRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createStaff(request, tenantId));
    }

    @PostMapping("/users/{id}/roles")
    @PreAuthorize("hasPermission(null, 'users:edit')")
    public ResponseEntity<Void> assignRoles(@PathVariable Long id,
                                            @RequestBody RolesRequest body,
                                            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        roleService.assignRolesToUser(id, Set.copyOf(body.roleIds()), tenantId,
                (Long) authentication.getPrincipal());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{id}/can-sell")
    @PreAuthorize("hasPermission(null, 'users:edit')")
    public ResponseEntity<Void> setCanSell(@PathVariable Long id, @RequestBody CanSellRequest body) {
        userService.setCanSell(id, TenantContext.getCurrentTenant(), body.canSell());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{id}/deactivate")
    @PreAuthorize("hasPermission(null, 'users:deactivate')")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        userService.deactivateUser(id, TenantContext.getCurrentTenant());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{id}/activate")
    @PreAuthorize("hasPermission(null, 'users:deactivate')")
    public ResponseEntity<Void> activate(@PathVariable Long id) {
        userService.activateUser(id, TenantContext.getCurrentTenant());
        return ResponseEntity.ok().build();
    }

    public record RolesRequest(List<Long> roleIds) {}

    public record CanSellRequest(boolean canSell) {}
}
