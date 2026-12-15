package duka.calpectechnologies.co.ke.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Looks up the single active session id stored for a principal.
 * Raw JDBC is used so the lookup is independent of the tenant Hibernate filter.
 */
@Service
@RequiredArgsConstructor
public class SessionService {

    private final JdbcTemplate jdbcTemplate;

    public String findActiveSessionId(boolean platform, Long principalId) {
        String table = platform ? "platform_admins" : "users";
        List<String> ids = jdbcTemplate.query(
                "SELECT current_session_id FROM " + table + " WHERE id = ?",
                (rs, rowNum) -> rs.getString(1),
                principalId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /**
     * A token is valid when its session id matches the stored active session.
     * Tokens issued before sessions existed (no sid) are still accepted while
     * the account has never signed in with the new scheme.
     */
    public boolean isCurrentSession(boolean platform, Long principalId, String tokenSessionId) {
        String activeSessionId = findActiveSessionId(platform, principalId);
        if (activeSessionId == null) {
            return tokenSessionId == null;
        }
        return activeSessionId.equals(tokenSessionId);
    }

    /**
     * Refreshes the "last active" timestamp for the live session, at most
     * once a minute so ordinary requests stay write-free.
     */
    public void touchSession(boolean platform, Long principalId, String sessionId) {
        if (sessionId == null) {
            return;
        }
        String table = platform ? "platform_admins" : "users";
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update(
                "UPDATE " + table + " SET current_session_last_seen_at = ? "
                        + "WHERE id = ? AND current_session_id = ? "
                        + "AND (current_session_last_seen_at IS NULL OR current_session_last_seen_at < ?)",
                now, principalId, sessionId, now.minusSeconds(60));
    }
}