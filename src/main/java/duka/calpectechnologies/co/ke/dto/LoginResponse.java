package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginResponse {

    private String authType;
    // PLATFORM_ADMIN, OWNER or SELLER - lets clients land on the right home
    private String role;
    // Permission keys for the caller's scope; drives role-based UI
    private Set<String> permissions;
    private String token;
    // Long-lived credential the mobile app keeps behind the fingerprint lock
    // so it can obtain a new access token after the short-lived one expires
    private String refreshToken;
    private String tokenType;
    private Long expiresIn;
    private Long userId;
    private Long tenantId;
    private String name;
    private String email;
    private String phone;
    private String avatarUrl;
    private Boolean mustChangePassword;
}
