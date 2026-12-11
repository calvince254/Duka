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
     * Single sign-in entry: platform admins and tenant users share this endpoint.
     * The response's authType tells the client where to route the user.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        LoginResponse response = authService.login(request, clientIp(httpRequest));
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
