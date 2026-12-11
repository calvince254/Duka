package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.RoleRequest;
import duka.calpectechnologies.co.ke.dto.RoleResponse;
import duka.calpectechnologies.co.ke.entity.Permission;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.UserRole;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ForbiddenException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.PermissionRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoleService {

    private static final Set<String> DEFAULT_SELLER_PERMISSIONS =
            Set.of("sales:view", "sales:create", "inventory:view");
    private static final String OWNER_ROLE_NAME = "OWNER";
    private static final String SELLER_ROLE_NAME = "SELLER";

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    /**
     * Get all roles for a tenant
     */
    @Transactional(readOnly = true)
    public List<RoleResponse> getAllRoles(Long tenantId) {
        return roleRepository.findAllByTenantId(tenantId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Get role by ID
     */
    @Transactional(readOnly = true)
    public RoleResponse getRole(Long roleId, Long tenantId) {
        Role role = roleRepository.findByIdAndTenantId(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));
        return toResponse(role);
    }

    /**
     * Create a new role
     */
    @Transactional
    public RoleResponse createRole(RoleRequest request, Long tenantId) {
        if (roleRepository.existsByNameAndTenantId(request.getName(), tenantId)) {
            throw new BadRequestException("Role name already exists");
        }

        Set<Permission> permissions = resolveTenantPermissions(request.getPermissionKeys());

        Role role = Role.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isSystemRole(false)
                .permissions(permissions)
                .build();

        Role savedRole = roleRepository.save(role);
        auditLogService.recordTenantAction("role", savedRole.getId(), "CREATE",
                "Created role " + savedRole.getName(),
                null, roleSnapshot(savedRole));

        return toResponse(savedRole);
    }

    /**
     * Update a role. The OWNER role is platform-managed and cannot change.
     * The SELLER system role keeps its name but each business decides which
     * permissions sellers get, so its description and permissions are editable.
     */
    @Transactional
    public RoleResponse updateRole(Long roleId, RoleRequest request, Long tenantId) {
        Role role = roleRepository.findByIdAndTenantId(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

        boolean systemRole = Boolean.TRUE.equals(role.getIsSystemRole());
        boolean sellerRole = systemRole && SELLER_ROLE_NAME.equals(role.getName());
        if (systemRole && !sellerRole) {
            throw new ForbiddenException("The owner role cannot be edited");
        }

        String requestedName = request.getName().trim();
        if (systemRole && !role.getName().equals(requestedName)) {
            throw new BadRequestException("The seller role keeps its name; only its permissions can change");
        }

        if (!role.getName().equals(requestedName)
                && roleRepository.existsByNameAndTenantId(requestedName, tenantId)) {
            throw new BadRequestException("Role name already exists");
        }

        Set<Permission> permissions = resolveTenantPermissions(request.getPermissionKeys());
        Map<String, Object> before = roleSnapshot(role);

        if (!systemRole) {
            role.setName(requestedName);
        }
        role.setDescription(request.getDescription());
        role.setPermissions(permissions);

        Role savedRole = roleRepository.save(role);
        auditLogService.recordTenantAction("role", savedRole.getId(), "UPDATE",
                "Updated role " + savedRole.getName(),
                before, roleSnapshot(savedRole));

        return toResponse(savedRole);
    }

    /**
     * Delete a role
     */
    @Transactional
    public void deleteRole(Long roleId, Long tenantId) {
        Role role = roleRepository.findByIdAndTenantId(roleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

        if (Boolean.TRUE.equals(role.getIsSystemRole())) {
            throw new ForbiddenException("System roles cannot be deleted");
        }

        List<UserRole> userRoles = userRoleRepository.findAllByRoleId(roleId);
        userRoleRepository.deleteAll(userRoles);

        auditLogService.recordTenantAction("role", roleId, "DELETE",
                "Deleted role " + role.getName(), roleSnapshot(role), null);

        roleRepository.delete(role);
    }

    /**
     * Assign roles to a user
     */
    @Transactional
    public void assignRolesToUser(Long userId, Set<Long> roleIds, Long tenantId, Long assignedBy) {
        // The user must belong to this tenant; never touch another business's staff.
        var user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BadRequestException("At least one role must be assigned");
        }

        for (Long roleId : roleIds) {
            roleRepository.findByIdAndTenantId(roleId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));
        }

        List<UserRole> existing = userRoleRepository.findAllByUserId(userId);
        Set<Long> before = existing.stream().map(UserRole::getRoleId).collect(Collectors.toSet());

        userRoleRepository.deleteAll(existing);

        for (Long roleId : roleIds) {
            userRoleRepository.save(UserRole.builder()
                    .userId(userId)
                    .roleId(roleId)
                    .assignedBy(assignedBy)
                    .build());
        }

        auditLogService.recordTenantAction("user", userId, "UPDATE",
                "Changed roles for " + user.getName(),
                Map.of("roleIds", before), Map.of("roleIds", roleIds));
    }

    /**
     * Create the OWNER system role for a tenant with every business permission.
     */
    @Transactional
    public Role createOwnerRole(Long tenantId) {
        Set<Permission> permissions = new HashSet<>(
                permissionRepository.findByScope(PermissionScope.TENANT));

        Role ownerRole = Role.builder()
                .tenantId(tenantId)
                .name("OWNER")
                .description("Business owner with full access")
                .isSystemRole(true)
                .permissions(permissions)
                .build();

        return roleRepository.save(ownerRole);
    }

    /**
     * Create the default SELLER system role for a tenant if it is missing.
     */
    @Transactional
    public Role createSellerRole(Long tenantId) {
        Role existing = roleRepository.findByNameAndTenantId("SELLER", tenantId).orElse(null);
        if (existing != null) {
            return existing;
        }
        Set<Permission> permissions = new HashSet<>(
                permissionRepository.findByKeyIn(DEFAULT_SELLER_PERMISSIONS));
        Role sellerRole = Role.builder()
                .tenantId(tenantId)
                .name("SELLER")
                .description("Counter staff: sell, view sales and products")
                .isSystemRole(true)
                .permissions(permissions)
                .build();
        return roleRepository.save(sellerRole);
    }

    private Set<Permission> resolveTenantPermissions(Set<String> permissionKeys) {
        List<Permission> permissions = permissionRepository.findByKeyIn(permissionKeys);
        if (permissions.size() != permissionKeys.size()) {
            throw new BadRequestException("One or more permission keys are invalid");
        }
        if (permissions.stream().anyMatch(p -> p.getScope() != PermissionScope.TENANT)) {
            throw new BadRequestException("Only business permissions can be attached to a role");
        }
        return new HashSet<>(permissions);
    }

    private Map<String, Object> roleSnapshot(Role role) {
        return Map.of(
                "name", role.getName(),
                "description", role.getDescription() != null ? role.getDescription() : "",
                "permissions", role.getPermissions().stream()
                        .map(Permission::getKey)
                        .collect(Collectors.toCollection(java.util.TreeSet::new)));
    }

    private RoleResponse toResponse(Role role) {
        Set<String> permissionKeys = role.getPermissions()
                .stream()
                .map(Permission::getKey)
                .collect(Collectors.toSet());

        return RoleResponse.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .isSystemRole(role.getIsSystemRole())
                .permissions(permissionKeys)
                .userCount((long) userRoleRepository.findAllByRoleId(role.getId()).size())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .build();
    }
}