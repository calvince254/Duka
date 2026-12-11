package duka.calpectechnologies.co.ke.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.entity.AuditLog;
import duka.calpectechnologies.co.ke.repository.AuditLogRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final TenantRepository tenantRepository;
    private final ObjectMapper objectMapper;

    /**
     * Records a mutation performed by the signed-in platform admin.
     */
    public void recordPlatformAction(String entityType, Long entityId, String action,
                                     String summary, Map<String, Object> before,
                                     Map<String, Object> after) {
        Long tenantId = null;
        String tenantName = null;
        Object targetTenant = after != null ? after.get("tenantId") : null;
        if (targetTenant instanceof Number number) {
            tenantId = number.longValue();
            tenantName = tenantRepository.findById(tenantId).map(t -> t.getName()).orElse(null);
        }
        save(tenantId, tenantName, "PLATFORM", actorId(), actorName(true),
                entityType, entityId, action, summary, before, after);
    }

    /**
     * Records a mutation performed by a tenant user on their own data.
     */
    public void recordTenantAction(String entityType, Long entityId, String action,
                                   String summary, Map<String, Object> before,
                                   Map<String, Object> after) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return;
        }
        String tenantName = tenantRepository.findById(tenantId).map(t -> t.getName()).orElse(null);
        save(tenantId, tenantName, "TENANT", actorId(), actorName(false),
                entityType, entityId, action, summary, before, after);
    }

    /**
     * Records a sign-in attempt (successful or failed). Runs in its own
     * transaction because the login flow is read-only and the outcome must
     * still be persisted when the login itself throws.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogin(boolean platform, boolean success, Long tenantId, Long actorId,
                            String actorName, String email, String role, String reason, String ip) {
        try {
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("email", email);
            after.put("result", success ? "SUCCESS" : "FAILURE");
            if (role != null) {
                after.put("role", role);
            }
            if (reason != null) {
                after.put("reason", reason);
            }
            if (ip != null) {
                after.put("ip", ip);
            }

            String tenantName = null;
            if (tenantId != null) {
                tenantName = tenantRepository.findById(tenantId).map(t -> t.getName()).orElse(null);
            }
            String who = actorName != null ? actorName : email;
            String summary = (success ? "Successful sign-in by " : "Failed sign-in attempt for ") + who;
            save(tenantId, tenantName, platform ? "PLATFORM" : "TENANT", actorId, who,
                    "auth", null, success ? "LOGIN" : "LOGIN_FAILED", summary, null, after);
        } catch (Exception ex) {
            log.warn("Could not write login audit for {}: {}", email, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> search(Long tenantId, String entityType, String action,
                                 LocalDateTime from, LocalDateTime to, Pageable pageable) {
        return auditLogRepository.search(tenantId,
                blankToNull(entityType), blankToNull(action), from, to, pageable);
    }

    private void save(Long tenantId, String tenantName, String actorType, Long actorId,
                      String actorName, String entityType, Long entityId, String action,
                      String summary, Map<String, Object> before, Map<String, Object> after) {
        try {
            auditLogRepository.save(AuditLog.builder()
                    .tenantId(tenantId)
                    .tenantName(tenantName)
                    .actorType(actorType)
                    .actorId(actorId)
                    .actorName(actorName)
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .summary(summary)
                    .beforeJson(toJson(before))
                    .afterJson(toJson(after))
                    .build());
        } catch (Exception ex) {
            // Auditing must never break the business operation it describes.
            log.warn("Could not write audit log for {} {}: {}", entityType, entityId, ex.getMessage());
        }
    }

    private Long actorId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            return null;
        }
        return id;
    }

    private String actorName(boolean platform) {
        Long actorId = actorId();
        if (actorId == null) {
            return "System";
        }
        if (platform) {
            return platformAdminRepository.findById(actorId).map(a -> a.getName()).orElse("Platform Admin");
        }
        return userRepository.findById(actorId).map(u -> u.getName()).orElse("User");
    }

    private String toJson(Map<String, Object> value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return null;
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
