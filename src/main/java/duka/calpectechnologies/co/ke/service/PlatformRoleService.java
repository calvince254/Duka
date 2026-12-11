package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PlatformAdminCreateRequest;
import duka.calpectechnologies.co.ke.dto.PlatformAdminResponse;
import duka.calpectechnologies.co.ke.dto.PlatformRoleRequest;
import duka.calpectechnologies.co.ke.dto.PlatformRoleResponse;
import duka.calpectechnologies.co.ke.entity.Permission;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import duka.calpectechnologies.co.ke.entity.PlatformAdminRole;
import duka.calpectechnologies.co.ke.entity.PlatformRole;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ForbiddenException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.PermissionRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRoleRepository;
import duka.calpectechnologies.co.ke.repository.PlatformRoleRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformRoleService {

    private final PlatformRoleRepository platformRoleRepository;
    private final PlatformAdminRoleRepository platformAdminRoleRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    // ---------- Roles ----------

    @Transactional(readOnly = true)
    public List<PlatformRoleResponse> listRoles() {
        return platformRoleRepository.findAllByOrderByNameAsc().stream()
                .map(this::toRoleResponse)
                .toList();
    }

    @Transactional
    public PlatformRoleResponse createRole(PlatformRoleRequest request) {
        String name = request.getName().trim();
        if (platformRoleRepository.existsByName(name)) {
            throw new BadRequestException("Role name already exists");
        }
        Set<Permission> permissions = resolvePlatformPermissions(request.getPermissionKeys());

        PlatformRole role = platformRoleRepository.save(PlatformRole.builder()
                .name(name)
                .description(request.getDescription())
                .isSystemRole(false)
                .permissions(permissions)
                .build());

        auditLogService.recordPlatformAction("platform-role", role.getId(), "CREATE",
                "Created platform role " + role.getName(), null, roleSnapshot(role));
        return toRoleResponse(role);
    }

    @Transactional
    public PlatformRoleResponse updateRole(Long roleId, PlatformRoleRequest request) {
        PlatformRole role = platformRoleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("PlatformRole", "id", roleId));

        if (Boolean.TRUE.equals(role.getIsSystemRole())) {
            throw new ForbiddenException("System roles cannot be edited");
        }

        String name = request.getName().trim();
        if (platformRoleRepository.existsByNameAndIdNot(name, roleId)) {
            throw new BadRequestException("Role name already exists");
        }

        Set<Permission> permissions = resolvePlatformPermissions(request.getPermissionKeys());
        Map<String, Object> before = roleSnapshot(role);

        role.setName(name);
        role.setDescription(request.getDescription());
        role.setPermissions(permissions);
        PlatformRole saved = platformRoleRepository.save(role);

        auditLogService.recordPlatformAction("platform-role", roleId, "UPDATE",
                "Updated platform role " + saved.getName(), before, roleSnapshot(saved));
        return toRoleResponse(saved);
    }

    @Transactional
    public void deleteRole(Long roleId) {
        PlatformRole role = platformRoleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("PlatformRole", "id", roleId));

        if (Boolean.TRUE.equals(role.getIsSystemRole())) {
            throw new ForbiddenException("System roles cannot be deleted");
        }

        List<PlatformAdminRole> links = platformAdminRoleRepository.findAllByPlatformRoleId(roleId);
        platformAdminRoleRepository.deleteAll(links);

        auditLogService.recordPlatformAction("platform-role", roleId, "DELETE",
                "Deleted platform role " + role.getName(), roleSnapshot(role), null);
        platformRoleRepository.delete(role);
    }

    // ---------- Admins ----------

    @Transactional(readOnly = true)
    public List<PlatformAdminResponse> listAdmins() {
        return platformAdminRepository.findAll().stream()
                .map(this::toAdminResponse)
                .toList();
    }

    @Transactional
    public PlatformAdminResponse createAdmin(PlatformAdminCreateRequest request, Long createdBy) {
        // One email belongs to exactly one account across the whole platform.
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (platformAdminRepository.existsByEmail(email) || userRepository.existsByEmail(email)) {
            throw new BadRequestException("An account with this email already exists");
        }
        List<PlatformRole> roles = resolveRoles(request.getRoleIds());

        PlatformAdmin admin = platformAdminRepository.save(PlatformAdmin.builder()
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .build());

        for (PlatformRole role : roles) {
            platformAdminRoleRepository.save(PlatformAdminRole.builder()
                    .platformAdminId(admin.getId())
                    .platformRoleId(role.getId())
                    .assignedBy(createdBy)
                    .build());
        }

        auditLogService.recordPlatformAction("platform-admin", admin.getId(), "CREATE",
                "Added platform admin " + admin.getName() + " (" + email + ")", null,
                Map.of("name", admin.getName(), "email", email,
                        "roles", roles.stream().map(PlatformRole::getName)
                                .collect(Collectors.toCollection(TreeSet::new))));

        log.info("Platform admin created: {} ({}) by {}", admin.getName(), email, createdBy);
        return toAdminResponse(admin);
    }

    @Transactional
    public PlatformAdminResponse assignRoles(Long adminId, List<Long> roleIds, Long assignedBy) {
        PlatformAdmin admin = platformAdminRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("PlatformAdmin", "id", adminId));
        List<PlatformRole> roles = resolveRoles(roleIds);

        Set<Long> before = new HashSet<>(
                platformAdminRoleRepository.findRoleIdsByPlatformAdminId(adminId));
        platformAdminRoleRepository.deleteAllByPlatformAdminId(adminId);
        for (PlatformRole role : roles) {
            platformAdminRoleRepository.save(PlatformAdminRole.builder()
                    .platformAdminId(adminId)
                    .platformRoleId(role.getId())
                    .assignedBy(assignedBy)
                    .build());
        }

        auditLogService.recordPlatformAction("platform-admin", adminId, "UPDATE",
                "Changed roles for platform admin " + admin.getName(),
                Map.of("roleIds", before),
                Map.of("roleIds", roleIds.stream().collect(Collectors.toCollection(TreeSet::new))));
        return toAdminResponse(admin);
    }

    // ---------- Helpers ----------

    private List<PlatformRole> resolveRoles(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BadRequestException("At least one role must be assigned");
        }
        return roleIds.stream()
                .distinct()
                .map(id -> platformRoleRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("PlatformRole", "id", id)))
                .toList();
    }

    private Set<Permission> resolvePlatformPermissions(Set<String> permissionKeys) {
        List<Permission> permissions = permissionRepository.findByKeyIn(permissionKeys);
        if (permissions.size() != permissionKeys.size()) {
            throw new BadRequestException("One or more permission keys are invalid");
        }
        if (permissions.stream().anyMatch(p -> p.getScope() != PermissionScope.PLATFORM)) {
            throw new BadRequestException("Only platform permissions can be attached to a platform role");
        }
        return new HashSet<>(permissions);
    }

    private Map<String, Object> roleSnapshot(PlatformRole role) {
        return Map.of(
                "name", role.getName(),
                "description", role.getDescription() != null ? role.getDescription() : "",
                "permissions", role.getPermissions().stream()
                        .map(Permission::getKey)
                        .collect(Collectors.toCollection(TreeSet::new)));
    }

    private PlatformRoleResponse toRoleResponse(PlatformRole role) {
        Set<String> keys = role.getPermissions().stream()
                .map(Permission::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
        return PlatformRoleResponse.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .isSystemRole(role.getIsSystemRole())
                .permissions(keys)
                .adminCount((long) platformAdminRoleRepository.findAllByPlatformRoleId(role.getId()).size())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .build();
    }

    private PlatformAdminResponse toAdminResponse(PlatformAdmin admin) {
        List<PlatformRole> roles = platformAdminRoleRepository.findAllByPlatformAdminId(admin.getId())
                .stream()
                .map(link -> platformRoleRepository.findById(link.getPlatformRoleId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
        return PlatformAdminResponse.builder()
                .id(admin.getId())
                .name(admin.getName())
                .email(admin.getEmail())
                .roleIds(roles.stream().map(PlatformRole::getId).toList())
                .roleNames(roles.stream().map(PlatformRole::getName).toList())
                .createdAt(admin.getCreatedAt())
                .build();
    }
}