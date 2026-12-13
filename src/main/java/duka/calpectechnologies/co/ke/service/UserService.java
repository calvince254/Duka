package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.CreateStaffRequest;
import duka.calpectechnologies.co.ke.dto.CreateStaffResponse;
import duka.calpectechnologies.co.ke.dto.TenantUserResponse;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.util.PasswordGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final RoleService roleService;
    private final AuditLogService auditLogService;

    /**
     * Create a new staff member with temporary password
     */
    @Transactional
    public CreateStaffResponse createStaff(CreateStaffRequest request, Long tenantId) {
        // One email belongs to exactly one account across the whole platform.
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email) || platformAdminRepository.existsByEmail(email)) {
            throw new BadRequestException("An account with this email already exists");
        }

        // Get tenant name for email
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", "id", tenantId));

        // Generate secure temporary password
        String tempPassword = PasswordGenerator.generateSecurePassword();

        boolean canSell = request.getCanSell() == null || request.getCanSell();
        if (canSell) {
            ensureSellerSlotAvailable(tenantId, null);
        }

        // Create user
        User user = User.builder()
                .tenantId(tenantId)
                .name(request.getName())
                .email(email)
                .passwordHash(passwordEncoder.encode(tempPassword))
                .mustChangePassword(true)
                .active(true)
                .canSell(canSell)
                .emailVerified(true)
                .build();

        User savedUser = userRepository.save(user);
        roleService.assignRolesToUser(savedUser.getId(), new java.util.HashSet<>(request.getRoleIds()),
                tenantId, savedUser.getId());
        auditLogService.recordTenantAction("user", savedUser.getId(), "CREATE",
                savedUser.getName() + " (" + savedUser.getEmail() + ")", null,
                java.util.Map.of("name", savedUser.getName(), "email", savedUser.getEmail(),
                        "canSell", savedUser.getCanSell()));

        // The password is a secret: it is only ever sent to the new user's inbox,
        // never returned in the API response or shown to the creating admin.
        boolean emailSent = emailService.sendStaffWelcomeEmail(
                email,
                request.getName(),
                tempPassword,
                tenant.getName()
        );

        log.info("Staff member created: {} ({}) for tenant {}", 
                savedUser.getName(), savedUser.getEmail(), tenantId);

        return CreateStaffResponse.builder()
                .userId(savedUser.getId())
                .name(savedUser.getName())
                .email(savedUser.getEmail())
                .message(emailSent
                        ? "Staff member created. Login details were emailed to " + savedUser.getEmail() + "."
                        : "Staff member created, but the welcome email could not be sent. Check the mail settings and reset their password.")
                .emailSent(emailSent)
                .build();
    }

    /**
     * Get all users in the current tenant with their roles
     */
    @Transactional(readOnly = true)
    public List<TenantUserResponse> getAllUsers(Long tenantId) {
        return userRepository.findAllByTenantId(tenantId).stream()
                .map(user -> TenantUserResponse.from(user, rolesOf(user.getId(), tenantId)))
                .toList();
    }

    private List<Role> rolesOf(Long userId, Long tenantId) {
        return userRoleRepository.findRoleIdsByUserId(userId).stream()
                .map(roleId -> roleRepository.findByIdAndTenantId(roleId, tenantId).orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private boolean isOwner(Long userId, Long tenantId) {
        return rolesOf(userId, tenantId).stream()
                .anyMatch(role -> Boolean.TRUE.equals(role.getIsSystemRole())
                        && "OWNER".equals(role.getName()));
    }

    /**
     * Single Seller sync permits one active seller; multi-seller modes do not.
     */
    private void ensureSellerSlotAvailable(Long tenantId, Long excludeUserId) {
        boolean singleSeller = tenantSettingsRepository.findByTenantId(tenantId)
                .map(settings -> settings.getSyncMode() == TenantSettings.SyncMode.SINGLE_SELLER)
                .orElse(false);
        if (!singleSeller) {
            return;
        }
        long otherSellers = excludeUserId == null
                ? userRepository.countSellersByTenantId(tenantId)
                : userRepository.countOtherActiveSellers(tenantId, excludeUserId);
        if (otherSellers > 0) {
            throw new BadRequestException(
                    "Single Seller sync allows only one person to sell. "
                            + "Switch the sync mode to a multi-seller option first.");
        }
    }

    @Transactional
    public void setCanSell(Long userId, Long tenantId, boolean canSell) {
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (canSell && Boolean.TRUE.equals(user.getActive())) {
            ensureSellerSlotAvailable(tenantId, userId);
        }
        user.setCanSell(canSell);
        userRepository.save(user);
        auditLogService.recordTenantAction("user", userId, "UPDATE",
                user.getName() + " selling access", java.util.Map.of("canSell", !canSell),
                java.util.Map.of("canSell", canSell));
    }

    /**
     * Get user by ID (tenant-scoped)
     */
    @Transactional(readOnly = true)
    public User getUserById(Long userId, Long tenantId) {
        return userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    /**
     * Deactivate a user. The owner account is exempt so the business can
     * never lock itself out of its own shop.
     */
    @Transactional
    public void deactivateUser(Long userId, Long tenantId) {
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        if (isOwner(userId, tenantId)) {
            throw new BadRequestException("The owner account cannot be deactivated");
        }
        
        user.setActive(false);
        userRepository.save(user);
        auditLogService.recordTenantAction("user", userId, "DEACTIVATE",
                user.getName() + " (" + user.getEmail() + ")", java.util.Map.of("active", true),
                java.util.Map.of("active", false));
        
        log.info("User deactivated: {} ({})", user.getName(), user.getEmail());
    }

    /**
     * Reactivate a user
     */
    @Transactional
    public void activateUser(Long userId, Long tenantId) {
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (Boolean.TRUE.equals(user.getCanSell())) {
            ensureSellerSlotAvailable(tenantId, userId);
        }
        
        user.setActive(true);
        userRepository.save(user);
        auditLogService.recordTenantAction("user", userId, "ACTIVATE",
                user.getName() + " (" + user.getEmail() + ")", java.util.Map.of("active", false),
                java.util.Map.of("active", true));
        
        log.info("User activated: {} ({})", user.getName(), user.getEmail());
    }
}
