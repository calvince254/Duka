package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.EmailNotVerifiedException;
import duka.calpectechnologies.co.ke.exception.ForbiddenException;
import duka.calpectechnologies.co.ke.exception.SessionConflictException;
import duka.calpectechnologies.co.ke.exception.TenantInactiveException;
import duka.calpectechnologies.co.ke.exception.UnauthorizedException;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import duka.calpectechnologies.co.ke.security.JwtTokenProvider;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.util.SessionClientInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final TenantRepository tenantRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;
    private final PermissionService permissionService;
    private final EmailService emailService;
    private final AvatarStorageService avatarStorageService;
    private final PlatformSettingsService platformSettingsService;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    /**
     * Single sign-in entry point: platform admins are matched first,
     * everything else falls through to tenant users.
     */
    @Transactional
    public LoginResponse login(LoginRequest request, String ip, String userAgent) {
        String device = SessionClientInfo.deviceLabel(request.getDevice(), userAgent);
        String location = SessionClientInfo.location(request.getTimezone());
        PlatformAdmin admin = platformAdminRepository.findByEmail(request.getEmail()).orElse(null);
        if (admin != null) {
            if (!passwordEncoder.matches(request.getPassword(), admin.getPasswordHash())) {
                auditLogService.recordLogin(true, false, null, admin.getId(), admin.getName(),
                        admin.getEmail(), "PLATFORM_ADMIN", "Incorrect password", ip, device, location);
                throw new UnauthorizedException("Invalid email or password");
            }

            if (admin.getCurrentSessionId() != null && !Boolean.TRUE.equals(request.getForceLogin())) {
                throw sessionConflict(request,
                        admin.getCurrentSessionClientId(),
                        admin.getCurrentSessionDevice(),
                        admin.getCurrentSessionLocation(),
                        admin.getCurrentSessionStartedAt(),
                        admin.getCurrentSessionLastSeenAt());
            }

            String sessionId = UUID.randomUUID().toString();
            LocalDateTime now = LocalDateTime.now();
            admin.setCurrentSessionId(sessionId);
            admin.setCurrentSessionClientId(SessionClientInfo.cleanClientId(request.getClientId()));
            admin.setCurrentSessionDevice(device);
            admin.setCurrentSessionLocation(location);
            admin.setCurrentSessionStartedAt(now);
            admin.setCurrentSessionLastSeenAt(now);
            platformAdminRepository.save(admin);

            Set<String> permissions = permissionService.getPlatformAdminPermissions(admin.getId());
            String token = jwtTokenProvider.generatePlatformToken(
                    admin.getId(), sessionId, permissions, List.of("PLATFORM_ADMIN"));
            auditLogService.recordLogin(true, true, null, admin.getId(), admin.getName(),
                    admin.getEmail(), "PLATFORM_ADMIN", null, ip, device, location);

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

        User user = userRepository.findByEmail(request.getEmail()).orElse(null);
        if (user == null) {
            auditLogService.recordLogin(false, false, null, null, null,
                    request.getEmail(), null, "No active account with this email", ip, device, location);
            throw new UnauthorizedException("Invalid email or password");
        }

        String role = isOwner(user) ? "OWNER" : "SELLER";

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            auditLogService.recordLogin(false, false, user.getTenantId(), user.getId(), user.getName(),
                    user.getEmail(), role, "Incorrect password", ip, device, location);
            throw new UnauthorizedException("Invalid email or password");
        }

        // Only reveal deactivation after the password checks out, so the
        // message can't be used to probe which accounts exist.
        if (!Boolean.TRUE.equals(user.getActive())) {
            auditLogService.recordLogin(false, false, user.getTenantId(), user.getId(), user.getName(),
                    user.getEmail(), role, "Account deactivated", ip, device, location);
            throw new ForbiddenException(
                    "This account has been deactivated. Contact your business owner to reactivate it.");
        }

        if (Boolean.FALSE.equals(user.getEmailVerified())) {
            auditLogService.recordLogin(false, false, user.getTenantId(), user.getId(), user.getName(),
                    user.getEmail(), role, "Email not verified", ip, device, location);
            throw new EmailNotVerifiedException(
                    "Please verify your email address before signing in. "
                            + "Check your inbox for the activation link, or request a new one.",
                    user.getEmail());
        }

        requireActiveTenant(user, role, ip, device, location);

        if (user.getCurrentSessionId() != null && !Boolean.TRUE.equals(request.getForceLogin())) {
            throw sessionConflict(request,
                    user.getCurrentSessionClientId(),
                    user.getCurrentSessionDevice(),
                    user.getCurrentSessionLocation(),
                    user.getCurrentSessionStartedAt(),
                    user.getCurrentSessionLastSeenAt());
        }

        String sessionId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        user.setCurrentSessionId(sessionId);
        user.setCurrentSessionClientId(SessionClientInfo.cleanClientId(request.getClientId()));
        user.setCurrentSessionDevice(device);
        user.setCurrentSessionLocation(location);
        user.setCurrentSessionStartedAt(now);
        user.setCurrentSessionLastSeenAt(now);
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
                user.getEmail(), role, null, ip, device, location);

        return LoginResponse.builder()
                .authType("TENANT")
                .role(role)
                .permissions(permissions)
                .token(token)
                // Mobile clients keep this behind the fingerprint lock and
                // redeem it for a fresh access token when the old one expires
                .refreshToken(jwtTokenProvider.generateRefreshToken(
                        user.getId(), user.getTenantId(), sessionId))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(avatarStorageService.publicUrl(
                        user.getTenantId(), user.getId(), user.getAvatarPath()))
                .mustChangePassword(user.getMustChangePassword())
                .build();
    }

    private SessionConflictException sessionConflict(
            LoginRequest request,
            String activeClientId,
            String activeDevice,
            String activeLocation,
            LocalDateTime startedAt,
            LocalDateTime lastSeenAt) {
        String requestClientId = SessionClientInfo.cleanClientId(request.getClientId());
        boolean sameClient = requestClientId != null && requestClientId.equals(activeClientId);
        LocalDateTime lastActive = lastSeenAt != null ? lastSeenAt : startedAt;
        ActiveSessionInfo info = new ActiveSessionInfo(
                sameClient,
                activeDevice != null ? activeDevice : "Another device or browser",
                activeLocation,
                toEpochMillis(startedAt),
                toEpochMillis(lastActive));
        String message = sameClient
                ? "This account is already signed in on this browser or device."
                : "This account is already signed in on another device or browser.";
        return new SessionConflictException(message, info);
    }

    private Long toEpochMillis(LocalDateTime time) {
        return time == null
                ? null
                : time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private void clearSession(User user) {
        user.setCurrentSessionId(null);
        user.setCurrentSessionClientId(null);
        user.setCurrentSessionDevice(null);
        user.setCurrentSessionLocation(null);
        user.setCurrentSessionStartedAt(null);
        user.setCurrentSessionLastSeenAt(null);
    }

    private void clearSession(PlatformAdmin admin) {
        admin.setCurrentSessionId(null);
        admin.setCurrentSessionClientId(null);
        admin.setCurrentSessionDevice(null);
        admin.setCurrentSessionLocation(null);
        admin.setCurrentSessionStartedAt(null);
        admin.setCurrentSessionLastSeenAt(null);
    }

    private boolean isOwner(User user) {
        return roleRepository.findOwnerRole(user.getTenantId())
                .map(ownerRole -> userRoleRepository.existsByUserIdAndRoleId(user.getId(), ownerRole.getId()))
                .orElse(false);
    }

    /**
     * A deactivated shop keeps its data but nobody may sign in or keep working
     * until the platform reactivates it.
     */
    private Tenant requireActiveTenant(User user, String role, String ip,
                                       String device, String location) {
        Tenant tenant = tenantRepository.findById(user.getTenantId()).orElse(null);
        if (tenant == null || !tenant.isActive()) {
            auditLogService.recordLogin(false, false, user.getTenantId(), user.getId(),
                    user.getName(), user.getEmail(), role, "Shop deactivated", ip, device, location);
            throw new TenantInactiveException(platformSettingsService.deactivationMessage());
        }
        return tenant;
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
        if (!tenant.isActive()) {
            return ValidateTokenResponse.builder()
                    .valid(false)
                    .subscriptionStatus("inactive")
                    .message(platformSettingsService.deactivationMessage())
                    .build();
        }

        Subscription subscription = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        String subscriptionStatus = subscription == null
                ? "none" : subscription.getStatus().name().toLowerCase(Locale.ROOT);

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
                .refreshToken(jwtTokenProvider.generateRefreshToken(
                        user.getId(), user.getTenantId(), user.getCurrentSessionId()))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(avatarStorageService.publicUrl(
                        user.getTenantId(), user.getId(), user.getAvatarPath()))
                .mustChangePassword(false)
                .build();
    }

    /**
     * Exchanges a valid refresh token for a new access token. Used by the
     * mobile app after a fingerprint check when the short-lived token has
     * expired. The refresh token is bound to the single active session, so
     * a session ended on another device cannot be revived this way.
     */
    @Transactional
    public LoginResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()
                || !jwtTokenProvider.validateRefreshToken(refreshToken)) {
            throw new UnauthorizedException(
                    "Your saved fingerprint session has expired. Sign in with your password.");
        }

        Long userId = jwtTokenProvider.getUserIdFromToken(refreshToken);
        Long tenantId = jwtTokenProvider.getTenantIdFromToken(refreshToken);
        String sessionId = jwtTokenProvider.getSessionIdFromToken(refreshToken);

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || Boolean.FALSE.equals(user.getActive())
                || !user.getTenantId().equals(tenantId)) {
            throw new UnauthorizedException(
                    "This account is no longer available. Sign in with your password.");
        }

        if (sessionId == null || !sessionId.equals(user.getCurrentSessionId())) {
            throw new UnauthorizedException(
                    "This session was ended on another device. Sign in with your password.");
        }

        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        if (tenant == null || !tenant.isActive()) {
            throw new TenantInactiveException(platformSettingsService.deactivationMessage());
        }

        String role = isOwner(user) ? "OWNER" : "SELLER";
        Set<String> permissions = permissionService.getUserPermissions(user.getId(), user.getTenantId());
        String token = jwtTokenProvider.generateTenantToken(
                user.getId(),
                user.getTenantId(),
                user.getMustChangePassword(),
                sessionId,
                permissions,
                List.of(role)
        );

        return LoginResponse.builder()
                .authType("TENANT")
                .role(role)
                .permissions(permissions)
                .token(token)
                // Rotate the long-lived credential on every exchange
                .refreshToken(jwtTokenProvider.generateRefreshToken(
                        user.getId(), user.getTenantId(), sessionId))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(avatarStorageService.publicUrl(
                        user.getTenantId(), user.getId(), user.getAvatarPath()))
                .mustChangePassword(user.getMustChangePassword())
                .build();
    }

    /**
     * Ends the session carried by the token, if it is still the active one.
     */
    @Transactional
    public void logout(String token) {        if (token == null || !jwtTokenProvider.validateToken(token)) {
            return;
        }
        String sessionId = jwtTokenProvider.getSessionIdFromToken(token);
        Long principalId = jwtTokenProvider.getUserIdFromToken(token);

        if (jwtTokenProvider.isPlatformToken(token)) {
            platformAdminRepository.findById(principalId).ifPresent(admin -> {
                if (sessionId != null && sessionId.equals(admin.getCurrentSessionId())) {
                    clearSession(admin);
                    platformAdminRepository.save(admin);
                }
            });
        } else if (jwtTokenProvider.isTenantToken(token)) {
            userRepository.findById(principalId).ifPresent(user -> {
                if (sessionId != null && sessionId.equals(user.getCurrentSessionId())) {
                    clearSession(user);
                    userRepository.save(user);
                }
            });
        }
    }

    /**
     * Activates an account from the emailed verification link.
     */
    @Transactional
    public String verifyEmail(String token) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("Invalid verification link");
        }
        User user = userRepository.findByVerificationToken(token.trim())
                .orElseThrow(() -> new BadRequestException(
                        "This verification link is invalid or has already been used"));
        user.setEmailVerified(true);
        user.setVerificationToken(null);
        userRepository.save(user);
        log.info("Email verified for user: {}", user.getEmail());
        return "Your email has been verified. You can now sign in.";
    }

    /**
     * Re-sends the activation link. Always succeeds from the caller's point of
     * view so the endpoint cannot be used to probe registered emails.
     */
    @Transactional
    public void resendVerification(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        User user = userRepository.findByEmailAndActiveTrue(email.trim().toLowerCase(Locale.ROOT))
                .orElse(null);
        if (user == null || Boolean.TRUE.equals(user.getEmailVerified())) {
            return;
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        user.setVerificationToken(token);
        userRepository.save(user);

        Tenant tenant = tenantRepository.findById(user.getTenantId()).orElse(null);
        String businessName = tenant != null ? tenant.getName() : "your business";
        emailService.sendVerificationEmail(user.getEmail(), user.getName(), businessName,
                frontendBaseUrl + "/verify-email?token=" + token);
        log.info("Verification email re-sent to: {}", user.getEmail());
    }

    /**
     * Sends a password reset link and code to the account email. Always
     * succeeds from the caller's point of view so the endpoint cannot be
     * used to probe registered emails.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        String trimmed = email.trim();
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(1);
        String resetLink = frontendBaseUrl + "/reset-password?token=" + token;

        PlatformAdmin admin = platformAdminRepository.findByEmail(normalized)
                .or(() -> platformAdminRepository.findByEmail(trimmed))
                .orElse(null);
        if (admin != null) {
            admin.setResetToken(token);
            admin.setResetTokenExpiresAt(expiresAt);
            platformAdminRepository.save(admin);
            emailService.sendPasswordResetEmail(admin.getEmail(), admin.getName(), token, resetLink);
            log.info("Password reset email sent to platform admin: {}", admin.getEmail());
            return;
        }

        User user = userRepository.findByEmailAndActiveTrue(normalized)
                .or(() -> userRepository.findByEmailAndActiveTrue(trimmed))
                .orElse(null);
        if (user == null) {
            log.info("Password reset requested for an email with no active account");
            return;
        }
        user.setResetToken(token);
        user.setResetTokenExpiresAt(expiresAt);
        userRepository.save(user);
        emailService.sendPasswordResetEmail(user.getEmail(), user.getName(), token, resetLink);
        log.info("Password reset email sent to: {}", user.getEmail());
    }

    /**
     * Completes a password reset with the emailed code. Ends any active
     * session so the account must sign in again with the new password.
     */
    @Transactional
    public String resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirmation do not match");
        }
        String token = request.getToken() == null ? "" : request.getToken().trim();
        if (token.isEmpty()) {
            throw new BadRequestException("Reset code is required");
        }

        User user = userRepository.findByResetToken(token).orElse(null);
        if (user != null) {
            requireUnexpiredReset(user.getResetTokenExpiresAt());
            if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
                throw new BadRequestException(
                        "New password must be different from your current password");
            }
            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            user.setMustChangePassword(false);
            user.setEmailVerified(true);
            user.setVerificationToken(null);
            user.setResetToken(null);
            user.setResetTokenExpiresAt(null);
            user.setCurrentSessionId(null);
            userRepository.save(user);
            log.info("Password reset completed for user: {}", user.getEmail());
            return "Your password has been reset. Sign in with your new password.";
        }

        PlatformAdmin admin = platformAdminRepository.findByResetToken(token).orElse(null);
        if (admin != null) {
            requireUnexpiredReset(admin.getResetTokenExpiresAt());
            if (passwordEncoder.matches(request.getNewPassword(), admin.getPasswordHash())) {
                throw new BadRequestException(
                        "New password must be different from your current password");
            }
            admin.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            admin.setResetToken(null);
            admin.setResetTokenExpiresAt(null);
            admin.setCurrentSessionId(null);
            platformAdminRepository.save(admin);
            log.info("Password reset completed for platform admin: {}", admin.getEmail());
            return "Your password has been reset. Sign in with your new password.";
        }

        throw new BadRequestException(
                "This reset code is invalid or has already been used. Request a new one.");
    }

    private void requireUnexpiredReset(LocalDateTime expiresAt) {
        if (expiresAt == null || expiresAt.isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This reset code has expired. Request a new one.");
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
