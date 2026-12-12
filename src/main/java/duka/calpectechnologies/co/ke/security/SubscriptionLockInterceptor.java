package duka.calpectechnologies.co.ke.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.service.PlatformSettingsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Blocks business endpoints for deactivated tenants and for tenants whose
 * license has expired. Runs after TenantInterceptor so TenantContext is
 * populated; login and the tenant-subscription endpoints are excluded in
 * WebMvcConfig.
 */
@Component
@RequiredArgsConstructor
public class SubscriptionLockInterceptor implements HandlerInterceptor {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPackageRepository packageRepository;
    private final TenantRepository tenantRepository;
    private final PlatformSettingsService platformSettingsService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return true;
        }
        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        if (tenant != null && !tenant.isActive()) {
            writeJson(response, objectMapper.writeValueAsString(Map.of(
                    "error", "Shop deactivated",
                    "code", "TENANT_INACTIVE",
                    "message", platformSettingsService.deactivationMessage())));
            return false;
        }
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        if (subscription == null) {
            return true;
        }
        int graceDays = 3;
        if (subscription.getPackageId() != null) {
            SubscriptionPackage pkg = packageRepository
                    .findById(subscription.getPackageId()).orElse(null);
            if (pkg != null && pkg.getGraceDays() != null) {
                graceDays = Math.max(0, pkg.getGraceDays());
            }
        }
        if (!subscription.isLockedAt(LocalDateTime.now(), graceDays)) {
            return true;
        }
        writeJson(response,
                "{\"error\":\"Subscription expired\",\"code\":\"SUBSCRIPTION_EXPIRED\","
                        + "\"message\":\"Your license has expired. Choose a package and pay to continue.\"}");
        return false;
    }

    private void writeJson(HttpServletResponse response, String body) throws Exception {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(body);
    }
}
