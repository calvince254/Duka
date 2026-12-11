package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.SessionConflictException;
import duka.calpectechnologies.co.ke.exception.UnauthorizedException;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import duka.calpectechnologies.co.ke.security.JwtTokenProvider;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final PermissionService permissionService;

    /**
     * Single sign-in entry point: platform admins are matched first,
     * everything else falls through to tenant users.
     */
    @Transactional
    public LoginResponse login(LoginRequest request, String ip) {
        PlatformAdmin admin = platformAdminRepository.findByEmail(request.getEmail()).orElse(null);
        if (admin != null) {
            if (!passwordEncoder.matches(request.getPassword(), admin.getPasswordHash())) {
                auditLogService.recordLogin(true, false, null, admin.getId(), admin.getName(),
                        admin.getEmail(), "PLATFORM_ADMIN", "Incorrect password", ip);
                throw new UnauthorizedException("Invalid email or password");
            }

            if (admin.getCurrentSessionId() != null && !Boolean.TRUE.equals(request.getForceLogin())) {
                throw new SessionConflictException(
                        "This account is already signed in on another device or browser.");
            }

            String sessionId = UUID.randomUUID().toString();
            admin.setCurrentSessionId(sessionId);
            platformAdminRepository.save(admin);

            Set<String> permissions = permissionService.getPlatformAdminPermissions(admin.getId());
            String token = jwtTokenProvider.generatePlatformToken(
                    admin.getId(), sessionId, permissions, List.of("PLATFORM_ADMIN"));
            auditLogService.recordLogin(true, true, null, admin.getId(), admin.getName(),
                    admin.getEmail(), "PLATFORM_ADMIN", null, ip);

            return LoginResponse.builder()
                    .authType("PLATFORM")
                    .role("PLATFORM_ADMIN")
                    .permissions(permissions)
                    .token(token)
                    .tokenType("Bearer")
                    .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                    .name(admin.getName())
                    .email(admin.getEmail())
                    .mustChangePassword(false)
                    .build();
        }

        User user = userRepository.findByEmailAndActiveTrue(request.getEmail()).orElse(null);
        if (user == null) {
            auditLogService.recordLogin(false, false, null, null, null,
                    request.getEmail(), null, "No active account with this email", ip);
            throw new UnauthorizedException("Invalid email or password");
        }

        String role = isOwner(user) ? "OWNER" : "SELLER";

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            auditLogService.recordLogin(false, false, user.getTenantId(), user.getId(), user.getName(),
                    user.getEmail(), role, "Incorrect password", ip);
            throw new UnauthorizedException("Invalid email or password");
        }

        if (user.getCurrentSessionId() != null && !Boolean.TRUE.equals(request.getForceLogin())) {
            throw new SessionConflictException(
                    "This account is already signed in on another device or browser.");
        }

        String sessionId = UUID.randomUUID().toString();
        user.setCurrentSessionId(sessionId);
        userRepository.save(user);

        Set<String> permissions = permissionService.getUserPermissions(user.getId(), user.getTenantId());
        String token = jwtTokenProvider.generateTenantToken(
                user.getId(),
                user.getTenantId(),
                user.getMustChangePassword(),
                sessionId,
                permissions,
                List.of(role)
        );
        auditLogService.recordLogin(false, true, user.getTenantId(), user.getId(), user.getName(),
                user.getEmail(), role, null, ip);

        return LoginResponse.builder()
                .authType("TENANT")
                .role(role)
                .permissions(permissions)
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .mustChangePassword(user.getMustChangePassword())
                .build();
    }

    private boolean isOwner(User user) {
        return roleRepository.findOwnerRole(user.getTenantId())
                .map(ownerRole -> userRoleRepository.existsByUserIdAndRoleId(user.getId(), ownerRole.getId()))
                .orElse(false);
    }

    /**
     * Validate token and get subscription status with grace period token
     */
    @Transactional(readOnly = true)
    public ValidateTokenResponse validateToken(String token) {
        if (!jwtTokenProvider.validateTenantToken(token)) {
            return ValidateTokenResponse.builder()
                    .valid(false)
                    .message("Invalid or expired token")
                    .build();
        }

        Long userId = jwtTokenProvider.getUserIdFromToken(token);
        Long tenantId = jwtTokenProvider.getTenantIdFromToken(token);

        // Check if tenant exists
        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        if (tenant == null) {
            return ValidateTokenResponse.builder()
                    .valid(false)
                    .message("Tenant not found")
                    .build();
        }

        // TODO: Check subscription status once Subscription entity is created in Module 10
        // For now, assume all tenants are active
        String subscriptionStatus = "active";

        // Generate grace period token for offline use
        String gracePeriodToken = jwtTokenProvider.generateGracePeriodToken(userId, tenantId);
        long gracePeriodExpiresAt = jwtTokenProvider.getGracePeriodExpirationTime(gracePeriodToken);

        return ValidateTokenResponse.builder()
                .valid(true)
                .subscriptionStatus(subscriptionStatus)
                .gracePeriodToken(gracePeriodToken)
                .gracePeriodExpiresAt(gracePeriodExpiresAt)
                .message("Token validated successfully")
                .build();
    }

    /**
     * Change password - enforced server-side
     */
    @Transactional
    public LoginResponse changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("User not found"));

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }

        // Validate new password matches confirmation
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirmation do not match");
        }

        // Ensure new password is different from current
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from current password");
        }

        // Update password
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        if (user.getCurrentSessionId() == null) {
            user.setCurrentSessionId(UUID.randomUUID().toString());
        }
        userRepository.save(user);

        // Keep the same session, but drop the must_change_password flag
        Set<String> permissions = permissionService.getUserPermissions(user.getId(), user.getTenantId());
        String newToken = jwtTokenProvider.generateTenantToken(
                user.getId(),
                user.getTenantId(),
                false,
                user.getCurrentSessionId(),
                permissions,
                List.of(isOwner(user) ? "OWNER" : "SELLER")
        );

        log.info("Password changed successfully for user: {}", user.getEmail());

        return LoginResponse.builder()
                .authType("TENANT")
                .role(isOwner(user) ? "OWNER" : "SELLER")
                .permissions(permissions)
                .token(newToken)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .mustChangePassword(false)
                .build();
    }

    /**
     * Ends the session carried by the token, if it is still the active one.
     */
    @Transactional
    public void logout(String token) {
        if (token == null || !jwtTokenProvider.validateToken(token)) {
            return;
        }
        String sessionId = jwtTokenProvider.getSessionIdFromToken(token);
        Long principalId = jwtTokenProvider.getUserIdFromToken(token);

        if (jwtTokenProvider.isPlatformToken(token)) {
            platformAdminRepository.findById(principalId).ifPresent(admin -> {
                if (sessionId != null && sessionId.equals(admin.getCurrentSessionId())) {
                    admin.setCurrentSessionId(null);
                    platformAdminRepository.save(admin);
                }
            });
        } else if (jwtTokenProvider.isTenantToken(token)) {
            userRepository.findById(principalId).ifPresent(user -> {
                if (sessionId != null && sessionId.equals(user.getCurrentSessionId())) {
                    user.setCurrentSessionId(null);
                    userRepository.save(user);
                }
            });
        }
    }

    /**
     * Get current user from token
     */
    public Long getCurrentUserId(String token) {
        return jwtTokenProvider.getUserIdFromToken(token);
    }

    public Long getCurrentTenantId(String token) {
        return jwtTokenProvider.getTenantIdFromToken(token);
    }
}
