package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PermissionDto;
import duka.calpectechnologies.co.ke.entity.Permission;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.repository.PermissionRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRoleRepository;
import duka.calpectechnologies.co.ke.repository.PlatformRoleRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PermissionService {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PlatformRoleRepository platformRoleRepository;
    private final PlatformAdminRoleRepository platformAdminRoleRepository;

    /**
     * Catalog of permissions available to the caller's scope, grouped by module.
     */
    @Transactional(readOnly = true)
    public Map<String, List<PermissionDto>> getPermissionsGroupedByModule(PermissionScope scope) {
        return permissionRepository.findByScopeOrderByModuleAscDisplayOrderAsc(scope)
                .stream()
                .map(this::toDto)
                .collect(Collectors.groupingBy(PermissionDto::getModule,
                        LinkedHashMap::new, Collectors.toList()));
    }

    /**
     * Flat catalog of permission keys available to the caller's scope.
     */
    @Transactional(readOnly = true)
    public Set<String> getAllPermissionKeys(PermissionScope scope) {
        return permissionRepository.findByScope(scope)
                .stream()
                .map(Permission::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * Get a tenant user's flattened permission set (union of all their roles).
     * Only TENANT-scope permissions are ever granted through business roles.
     */
    @Transactional(readOnly = true)
    public Set<String> getUserPermissions(Long userId, Long tenantId) {
        List<Long> roleIds = userRoleRepository.findRoleIdsByUserId(userId);

        if (roleIds.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> permissions = new HashSet<>();
        for (Long roleId : roleIds) {
            Optional<Role> roleOpt = roleRepository.findByIdAndTenantId(roleId, tenantId);
            if (roleOpt.isPresent()) {
                Role role = roleOpt.get();

                // OWNER system role owns every business permission.
                if (Boolean.TRUE.equals(role.getIsSystemRole()) && "OWNER".equals(role.getName())) {
                    return getAllPermissionKeys(PermissionScope.TENANT);
                }

                role.getPermissions().stream()
                        .filter(p -> p.getScope() == PermissionScope.TENANT)
                        .forEach(p -> permissions.add(p.getKey()));
            }
        }

        return permissions;
    }

    /**
     * Check if a tenant user has a specific business permission.
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(Long userId, Long tenantId, String permissionKey) {
        return getUserPermissions(userId, tenantId).contains(permissionKey);
    }

    /**
     * Check if a tenant user has any of the specified business permissions.
     */
    @Transactional(readOnly = true)
    public boolean hasAnyPermission(Long userId, Long tenantId, String... permissionKeys) {
        Set<String> permissions = getUserPermissions(userId, tenantId);
        for (String key : permissionKeys) {
            if (permissions.contains(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Get a platform admin's flattened platform permission set (union of their platform roles).
     */
    @Transactional(readOnly = true)
    public Set<String> getPlatformAdminPermissions(Long platformAdminId) {
        List<Long> roleIds = platformAdminRoleRepository.findRoleIdsByPlatformAdminId(platformAdminId);
        if (roleIds.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> permissions = new LinkedHashSet<>();
        for (Long roleId : roleIds) {
            platformRoleRepository.findById(roleId).ifPresent(role ->
                    role.getPermissions().stream()
                            .filter(p -> p.getScope() == PermissionScope.PLATFORM)
                            .forEach(p -> permissions.add(p.getKey())));
        }
        return permissions;
    }

    @Transactional(readOnly = true)
    public boolean hasPlatformPermission(Long platformAdminId, String permissionKey) {
        return getPlatformAdminPermissions(platformAdminId).contains(permissionKey);
    }

    @Transactional(readOnly = true)
    public boolean isPlatformPermission(String permissionKey) {
        return permissionRepository.findByKey(permissionKey)
                .map(permission -> permission.getScope() == PermissionScope.PLATFORM)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isTenantPermission(String permissionKey) {
        return permissionRepository.findByKey(permissionKey)
                .map(permission -> permission.getScope() == PermissionScope.TENANT)
                .orElse(false);
    }

    private PermissionDto toDto(Permission permission) {
        return PermissionDto.builder()
                .id(permission.getId())
                .key(permission.getKey())
                .module(permission.getModule())
                .scope(permission.getScope().name())
                .description(permission.getDescription())
                .displayOrder(permission.getDisplayOrder())
                .build();
    }
}