package duka.calpectechnologies.co.ke.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Date;

@Component
public class JwtTokenProvider {

    public static final String AUDIENCE_TENANT = "tenant";
    public static final String AUDIENCE_PLATFORM = "platform";
    public static final String AUDIENCE_REFRESH = "refresh";
    
    private static final long GRACE_PERIOD_MS = 72 * 60 * 60 * 1000; // 72 hours

    private final SecretKey secretKey;
    private final long expirationMs;
    private final long refreshExpirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration}") long expirationMs,
            @Value("${jwt.refresh-expiration:2592000000}") long refreshExpirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /**
     * Generate a tenant user JWT token. The token carries the caller's rights
     * (permission keys and role names) and the id of the single active session
     * so older tokens are rejected once a newer sign-in replaces the session.
     */
    public String generateTenantToken(Long userId, Long tenantId, boolean mustChangePassword,
                                      String sessionId, Collection<String> permissions,
                                      Collection<String> roles) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .audience().add(AUDIENCE_TENANT).and()
                .claim("tenantId", tenantId)
                .claim("mustChangePassword", mustChangePassword)
                .claim("sid", sessionId)
                .claim("permissions", permissions)
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(secretKey)
                .compact();
    }

    /**
     * Generate a platform admin JWT token with rights and session id.
     */
    public String generatePlatformToken(Long adminId, String sessionId,
                                        Collection<String> permissions,
                                        Collection<String> roles) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(adminId.toString())
                .audience().add(AUDIENCE_PLATFORM).and()
                .claim("sid", sessionId)
                .claim("permissions", permissions)
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(secretKey)
                .compact();
    }

    /**
     * Generate a long-lived refresh token tied to the same single active
     * session. Mobile clients redeem it for a new access token after the
     * short-lived token expires.
     */
    public String generateRefreshToken(Long userId, Long tenantId, String sessionId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + refreshExpirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .audience().add(AUDIENCE_REFRESH).and()
                .claim("tenantId", tenantId)
                .claim("sid", sessionId)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(secretKey)
                .compact();
    }

    /**
     * Generate a grace period token for offline use
     */
    public String generateGracePeriodToken(Long userId, Long tenantId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + GRACE_PERIOD_MS);

        return Jwts.builder()
                .subject(userId.toString())
                .audience().add("grace").and()
                .claim("tenantId", tenantId)
                .claim("gracePeriod", true)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(secretKey)
                .compact();
    }

    public Long getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        return Long.parseLong(claims.getSubject());
    }

    public Long getTenantIdFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.get("tenantId", Long.class);
    }

    public Boolean getMustChangePasswordFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.get("mustChangePassword", Boolean.class);
    }

    public String getSessionIdFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.get("sid", String.class);
    }

    public String getAudienceFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims.getAudience() != null && !claims.getAudience().isEmpty()) {
            return claims.getAudience().iterator().next();
        }
        return null;
    }

    public boolean isTenantToken(String token) {
        return AUDIENCE_TENANT.equals(getAudienceFromToken(token));
    }

    public boolean isPlatformToken(String token) {
        return AUDIENCE_PLATFORM.equals(getAudienceFromToken(token));
    }

    public boolean isGracePeriodToken(String token) {
        return "grace".equals(getAudienceFromToken(token));
    }

    public boolean isRefreshToken(String token) {
        return AUDIENCE_REFRESH.equals(getAudienceFromToken(token));
    }

    public long getGracePeriodExpirationTime(String token) {
        Claims claims = parseToken(token);
        return claims.getExpiration().getTime();
    }

    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public boolean validateTenantToken(String token) {
        return validateToken(token) && isTenantToken(token);
    }

    public boolean validatePlatformToken(String token) {
        return validateToken(token) && isPlatformToken(token);
    }

    public boolean validateRefreshToken(String token) {
        return validateToken(token) && isRefreshToken(token);
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    private Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
