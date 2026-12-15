package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.PlatformSetting;
import duka.calpectechnologies.co.ke.service.AuthService;
import duka.calpectechnologies.co.ke.service.PlatformSettingsService;
import duka.calpectechnologies.co.ke.service.TenantService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final TenantService tenantService;
    private final PlatformSettingsService platformSettingsService;

    /**
     * Public owner sign-up: creates the tenant with a trial subscription and
     * an OWNER account using the chosen password.
     */
    @PostMapping("/register")
    public ResponseEntity<TenantRegistrationResponse> register(
            @Valid @RequestBody SelfRegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tenantService.selfRegister(request));
    }

    /**
     * Activates a self-registered account from the emailed verification link.
     */
    @GetMapping("/verify-email")
    public ResponseEntity<Map<String, Object>> verifyEmail(@RequestParam("token") String token) {
        return ResponseEntity.ok(Map.of("message", authService.verifyEmail(token)));
    }

    /**
     * Re-sends the activation link for an unverified account.
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, Object>> resendVerification(
            @RequestBody Map<String, String> body) {
        authService.resendVerification(body.get("email"));
        return ResponseEntity.ok(Map.of("message",
                "If this email needs verification, a new activation link is on its way."));
    }

    /**
     * Tells the public sign-up page whether self registration is open.
     */
    @GetMapping("/registration-status")
    public ResponseEntity<Map<String, Object>> registrationStatus() {
        PlatformSetting settings = platformSettingsService.getSettings();
        return ResponseEntity.ok(Map.of(
                "allowed", settings.isAllowSelfRegistration(),
                "platformName", settings.getPlatformName()));
    }

    /**
     * Sends a password reset link and code. Always returns the same message
     * so the endpoint cannot be used to probe registered emails.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, Object>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        authService.requestPasswordReset(request.getEmail());
        return ResponseEntity.ok(Map.of("message",
                "If an account exists for this email, a password reset link and code are on their way."));
    }

    /**
     * Completes a password reset using the emailed code.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, Object>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(Map.of("message", authService.resetPassword(request)));
    }

    /**
     * Single sign-in entry: platform admins and tenant users share this endpoint.
     * The response's authType tells the client where to route the user.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        LoginResponse response = authService.login(request, clientIp(httpRequest),
                httpRequest.getHeader("User-Agent"));
        return ResponseEntity.ok(response);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * Exchanges a refresh token for a new access token. The mobile app calls
     * this after a fingerprint check when its saved token has expired.
     */
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request.getRefreshToken()));
    }

    /**
     * Validate token and get subscription status with grace period token for offline use
     */
    @GetMapping("/validate")
    public ResponseEntity<ValidateTokenResponse> validateToken(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        ValidateTokenResponse response = authService.validateToken(token);
        return ResponseEntity.ok(response);
    }

    /**
     * Change password - required for users with must_change_password flag
     */
    @PostMapping("/change-password")
    public ResponseEntity<LoginResponse> changePassword(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody ChangePasswordRequest request) {
        String token = authHeader.replace("Bearer ", "");
        Long userId = authService.getCurrentUserId(token);
        LoginResponse response = authService.changePassword(userId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Logout - ends the active session carried by the token.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authHeader != null) {
            authService.logout(authHeader.replace("Bearer ", ""));
        }
        return ResponseEntity.ok().build();
    }
}
