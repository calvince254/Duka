package duka.calpectechnologies.co.ke.config;

import duka.calpectechnologies.co.ke.security.SubscriptionLockInterceptor;
import duka.calpectechnologies.co.ke.security.TenantInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;
    private final HibernateFilterConfig hibernateFilterConfig;
    private final SubscriptionLockInterceptor subscriptionLockInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // First, extract tenant from JWT and set in TenantContext.
        // Staff management lives under /api/auth and needs the tenant context
        // for permission checks, so no path is excluded here (requests without
        // a valid token are a no-op).
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**");
        
        // Then, enable the Hibernate filter with the tenant ID
        registry.addInterceptor(hibernateFilterConfig)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/**");

        // Finally, block expired licenses but keep login and the packages APIs reachable
        registry.addInterceptor(subscriptionLockInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/**",
                        "/api/platform/**",
                        "/api/store/**",
                        "/api/assistant/**",
                        "/api/tenant-subscription/**");
    }
}
