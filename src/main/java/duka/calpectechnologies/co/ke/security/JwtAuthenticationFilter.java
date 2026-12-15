package duka.calpectechnologies.co.ke.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final SessionService sessionService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String token = extractToken(request);
        String path = request.getRequestURI();

        if (token != null && jwtTokenProvider.validateToken(token)) {
            // Determine token type and validate against endpoint
            boolean isPlatformToken = jwtTokenProvider.isPlatformToken(token);
            boolean isTenantToken = jwtTokenProvider.isTenantToken(token);
            
            // Enforce audience-based access control
            if (path.startsWith("/api/platform/") && !isPlatformToken) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"error\": \"Platform endpoints require platform authentication\"}");
                return;
            }
            
            if (!path.startsWith("/api/platform/") && !path.startsWith("/api/auth/") && isPlatformToken) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"error\": \"Tenant endpoints require tenant authentication\"}");
                return;
            }

            Long userId = jwtTokenProvider.getUserIdFromToken(token);

            // One active session per account: a newer sign-in replaces the
            // stored session id, which invalidates every older token.
            String sessionId = jwtTokenProvider.getSessionIdFromToken(token);
            if (!sessionService.isCurrentSession(isPlatformToken, userId, sessionId)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"error\": \"This account was signed in on another device\", \"code\": \"SESSION_ENDED\"}");
                return;
            }
            sessionService.touchSession(isPlatformToken, userId, sessionId);

            // Check must_change_password enforcement for tenant tokens
            if (isTenantToken) {
                Boolean mustChangePassword = jwtTokenProvider.getMustChangePasswordFromToken(token);
                if (Boolean.TRUE.equals(mustChangePassword)) {
                    // Allow only password change and logout endpoints
                    if (!path.equals("/api/auth/change-password") && !path.equals("/api/auth/logout")) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json");
                        response.getWriter().write("{\"error\": \"Password change required\", \"code\": \"MUST_CHANGE_PASSWORD\"}");
                        return;
                    }
                }
            }

            List<SimpleGrantedAuthority> authorities = isPlatformToken 
                ? Collections.singletonList(new SimpleGrantedAuthority("ROLE_PLATFORM_ADMIN"))
                : Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"));

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }
}
