package duka.calpectechnologies.co.ke.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.entity.AiConfig;
import duka.calpectechnologies.co.ke.entity.AuditLog;
import duka.calpectechnologies.co.ke.entity.Expense;
import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import duka.calpectechnologies.co.ke.entity.PlatformRole;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.repository.AiConfigRepository;
import duka.calpectechnologies.co.ke.repository.AuditLogRepository;
import duka.calpectechnologies.co.ke.repository.ExpenseRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.PlatformRoleRepository;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.util.SessionClientInfo;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final AiConfigRepository aiConfigRepository;
    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final TenantRepository tenantRepository;
    private final ProductRepository productRepository;
    private final RoleRepository roleRepository;
    private final ExpenseRepository expenseRepository;
    private final SubscriptionPackageRepository subscriptionPackageRepository;
    private final PlatformRoleRepository platformRoleRepository;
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
        Long actorId = actorId();
        String[] origin = actorOrigin(true, actorId);
        save(tenantId, tenantName, "PLATFORM", actorId, actorName(true),
                entityType, entityId, action, summary, before, after, origin[0], origin[1]);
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
        Long actorId = actorId();
        String[] origin = actorOrigin(false, actorId);
        save(tenantId, tenantName, "TENANT", actorId, actorName(false),
                entityType, entityId, action, summary, before, after, origin[0], origin[1]);
    }

    /**
     * Records a sign-in attempt (successful or failed). Runs in its own
     * transaction because the login flow is read-only and the outcome must
     * still be persisted when the login itself throws.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogin(boolean platform, boolean success, Long tenantId, Long actorId,
                            String actorName, String email, String role, String reason, String ip,
                            String device, String location) {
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
            if (device != null) {
                after.put("device", device);
            }
            if (location != null) {
                after.put("location", location);
            }

            String tenantName = null;
            if (tenantId != null) {
                tenantName = tenantRepository.findById(tenantId).map(t -> t.getName()).orElse(null);
            }
            String who = actorName != null ? actorName : email;
            String summary = (success ? "Successful sign-in by " : "Failed sign-in attempt for ") + who;
            save(tenantId, tenantName, platform ? "PLATFORM" : "TENANT", actorId, who,
                    "auth", null, success ? "LOGIN" : "LOGIN_FAILED", summary, null, after,
                    device, location);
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
                      String summary, Map<String, Object> before, Map<String, Object> after,
                      String device, String location) {
        try {
            auditLogRepository.save(AuditLog.builder()
                    .tenantId(tenantId)
                    .tenantName(tenantName)
                    .actorType(actorType)
                    .actorId(actorId)
                    .actorName(actorName)
                    .entityType(entityType)
                    .entityId(entityId)
                    .entityLabel(resolveEntityLabel(entityType, entityId, tenantId, after))
                    .device(device)
                    .location(location)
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

    private String resolveEntityLabel(String entityType, Long entityId, Long tenantId,
                                      Map<String, Object> after) {
        if (entityType == null) {
            return null;
        }
        try {
            if ("product".equals(entityType) && entityId == null && after != null) {
                Object group = after.get("groupName");
                if (group instanceof String name && !name.isBlank()) {
                    return truncate(name, 200);
                }
            }
            if (entityId == null) {
                return null;
            }
            String label = switch (entityType) {
                case "product" -> tenantId == null ? null
                        : productRepository.findByIdAndTenantId(entityId, tenantId)
                                .map(Product::getName).orElse(null);
                case "user" -> userRepository.findById(entityId).map(User::getName).orElse(null);
                case "role" -> tenantId == null ? null
                        : roleRepository.findByIdAndTenantId(entityId, tenantId)
                                .map(Role::getName).orElse(null);
                case "tenant" -> tenantRepository.findById(entityId).map(Tenant::getName).orElse(null);
                case "package" -> subscriptionPackageRepository.findById(entityId)
                        .map(SubscriptionPackage::getName).orElse(null);
                case "platform-role" -> platformRoleRepository.findById(entityId)
                        .map(PlatformRole::getName).orElse(null);
                case "platform-admin" -> platformAdminRepository.findById(entityId)
                        .map(PlatformAdmin::getName).orElse(null);
                case "expense" -> tenantId == null ? null
                        : expenseRepository.findByIdAndTenantId(entityId, tenantId)
                                .map(Expense::getCategory).orElse(null);
                case "settings" -> "Business settings";
                case "platform-settings" -> "Platform settings";
                case "ai-config" -> {
                    String fromRepo = aiConfigRepository.findById(entityId)
                            .map(AiConfig::getName).orElse(null);
                    Object fallback = after != null ? after.get("name") : null;
                    yield fromRepo != null ? fromRepo
                            : fallback instanceof String s && !s.isBlank() ? s : null;
                }
                default -> null;
            };
            return truncate(label, 200);
        } catch (Exception ex) {
            log.debug("Could not resolve audit label for {} #{}: {}", entityType, entityId, ex.getMessage());
            return null;
        }
    }

    private String[] actorOrigin(boolean platform, Long actorId) {
        String device = null;
        String location = null;
        if (actorId != null) {
            try {
                if (platform) {
                    PlatformAdmin admin = platformAdminRepository.findById(actorId).orElse(null);
                    if (admin != null) {
                        device = admin.getCurrentSessionDevice();
                        location = admin.getCurrentSessionLocation();
                    }
                } else {
                    User user = userRepository.findById(actorId).orElse(null);
                    if (user != null) {
                        device = user.getCurrentSessionDevice();
                        location = user.getCurrentSessionLocation();
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not read session origin for actor {}: {}", actorId, ex.getMessage());
            }
        }
        if (device == null) {
            HttpServletRequest request = currentRequest();
            if (request != null) {
                String userAgent = request.getHeader("User-Agent");
                if (userAgent != null && !userAgent.isBlank()) {
                    device = SessionClientInfo.deviceLabel(null, userAgent);
                }
            }
        }
        return new String[]{device, location};
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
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

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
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
