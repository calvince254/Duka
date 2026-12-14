package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.SubscriptionResponse;
import duka.calpectechnologies.co.ke.dto.TenantResponse;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class PlatformAdminService {
    
    private final TenantRepository tenantRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuditLogService auditLogService;
    private final TenantSubscriptionService tenantSubscriptionService;
    private final StoreTokenService storeTokenService;
    
    public PlatformAdminService(TenantRepository tenantRepository,
                                 SubscriptionRepository subscriptionRepository,
                                 UserRepository userRepository,
                                 ProductRepository productRepository,
                                 SaleRepository saleRepository,
                                 TenantSettingsRepository tenantSettingsRepository,
                                 RoleRepository roleRepository,
                                 UserRoleRepository userRoleRepository,
                                 AuditLogService auditLogService,
                                 TenantSubscriptionService tenantSubscriptionService,
                                 StoreTokenService storeTokenService) {
        this.tenantRepository = tenantRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.auditLogService = auditLogService;
        this.tenantSubscriptionService = tenantSubscriptionService;
        this.storeTokenService = storeTokenService;
    }
    
    public Page<TenantResponse> getAllTenants(Pageable pageable) {
        return tenantRepository.findAll(pageable)
                .map(this::toTenantResponse);
    }
    
    public Page<TenantResponse> searchTenants(String search, Boolean active, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return tenantRepository.findByNameContainingIgnoreCase(search, pageable)
                    .map(this::toTenantResponse);
        } else if (active != null) {
            return tenantRepository.findByActive(active, pageable)
                    .map(this::toTenantResponse);
        }
        return getAllTenants(pageable);
    }
    
    public TenantResponse getTenantById(Long id) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + id));
        return toTenantResponse(tenant);
    }
    
    @Transactional
    public TenantResponse activateTenant(Long id) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + id));
        tenant.setActive(true);
        Tenant saved = tenantRepository.save(tenant);
        auditLogService.recordPlatformAction("tenant", saved.getId(), "ACTIVATE",
                "Tenant " + saved.getName() + " activated",
                Map.of("active", false), Map.of("active", true));
        return toTenantResponse(saved);
    }
    
    @Transactional
    public TenantResponse deactivateTenant(Long id) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + id));
        tenant.setActive(false);
        Tenant saved = tenantRepository.save(tenant);
        auditLogService.recordPlatformAction("tenant", saved.getId(), "DEACTIVATE",
                "Tenant " + saved.getName() + " deactivated",
                Map.of("active", true), Map.of("active", false));
        return toTenantResponse(saved);
    }
    
    @Transactional
    public void deleteTenant(Long id) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + id));
        
        // Check if tenant has any data
        long userCount = userRepository.countByTenantId(id);
        long productCount = productRepository.countByTenantIdAndActiveTrue(id);
        
        if (userCount > 1 || productCount > 0) {
            throw new BadRequestException("Cannot delete tenant with existing users or products. Deactivate instead.");
        }
        
        // Remove dependent rows first (subscription holds the FK to tenants)
        userRepository.findAllByTenantId(id)
                .forEach(user -> userRoleRepository.deleteAllByUserId(user.getId()));
        userRepository.deleteAll(userRepository.findAllByTenantId(id));
        roleRepository.deleteAll(roleRepository.findAllByTenantId(id));
        tenantSettingsRepository.findByTenantId(id).ifPresent(tenantSettingsRepository::delete);
        subscriptionRepository.findByTenantId(id).ifPresent(subscriptionRepository::delete);
        
        tenantRepository.delete(tenant);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("name", tenant.getName());
        snapshot.put("subdomain", tenant.getSubdomain());
        snapshot.put("contactEmail", tenant.getContactEmail());
        auditLogService.recordPlatformAction("tenant", id, "DELETE",
                "Tenant " + tenant.getName() + " deleted", snapshot, null);
    }
    
    public Map<String, Object> getPlatformStats() {
        Map<String, Object> stats = new HashMap<>();
        
        // Tenant stats
        stats.put("totalTenants", tenantRepository.count());
        stats.put("activeTenants", tenantRepository.countByActive(true));
        stats.put("inactiveTenants", tenantRepository.countByActive(false));
        
        // Subscription stats
        stats.put("activeSubscriptions", subscriptionRepository.countByStatus(Subscription.SubscriptionStatus.ACTIVE));
        stats.put("trialSubscriptions", subscriptionRepository.countByStatus(Subscription.SubscriptionStatus.TRIAL));
        stats.put("expiredSubscriptions", subscriptionRepository.countByStatus(Subscription.SubscriptionStatus.EXPIRED));
        stats.put("trialTenants", subscriptionRepository.countByStatus(Subscription.SubscriptionStatus.TRIAL));
        stats.put("suspendedTenants", subscriptionRepository.countByStatus(Subscription.SubscriptionStatus.SUSPENDED));
        stats.put("expiringSubscriptions", subscriptionRepository.countExpiring(
                LocalDateTime.now(), LocalDateTime.now().plusDays(7)));
        stats.put("monthlyRevenue", subscriptionRepository.sumMonthlyPriceActive());
        
        // Plan distribution
        stats.put("planDistribution", subscriptionRepository.countActiveByPlanType());
        
        // User stats
        stats.put("totalUsers", userRepository.count());
        
        // Product stats
        stats.put("totalProducts", productRepository.count());
        
        // Sales stats
        stats.put("totalSales", saleRepository.count());
        
        return stats;
    }
    
    public Page<SubscriptionResponse> getAllSubscriptions(Pageable pageable) {
        return subscriptionRepository.findAll(pageable)
                .map(this::toSubscriptionResponse);
    }
    
    private TenantResponse toTenantResponse(Tenant tenant) {
        TenantResponse response = new TenantResponse();
        response.setId(tenant.getId());
        response.setName(tenant.getName());
        response.setSubdomain(tenant.getSubdomain());
        response.setStoreCode(tenant.getStoreCode() != null && !tenant.getStoreCode().isBlank()
                ? tenant.getStoreCode()
                : storeTokenService.create(tenant.getId()));
        response.setContactEmail(tenant.getContactEmail());
        response.setContactPhone(tenant.getContactPhone());
        response.setActive(tenant.isActive());
        response.setCreatedAt(tenant.getCreatedAt());
        response.setUpdatedAt(tenant.getUpdatedAt());
        
        // Add user and product counts
        response.setUserCount((int) userRepository.countByTenantId(tenant.getId()));
        response.setProductCount((int) productRepository.countByTenantIdAndActiveTrue(tenant.getId()));
        
        tenantSettingsRepository.findByTenantId(tenant.getId())
                .ifPresent(settings -> response.setReceiptFooter(settings.getReceiptFooter()));
        
        // Add subscription info if available
        subscriptionRepository.findByTenantId(tenant.getId())
                .ifPresent(sub -> response.setSubscription(toSubscriptionResponse(sub)));
        
        return response;
    }
    
    private SubscriptionResponse toSubscriptionResponse(Subscription subscription) {
        SubscriptionResponse response = new SubscriptionResponse();
        response.setId(subscription.getId());
        response.setTenantId(subscription.getTenant().getId());
        response.setTenantName(subscription.getTenant().getName());
        response.setPlanType(subscription.getPlanType());
        response.setStatus(subscription.getStatus());
        response.setPackageId(subscription.getPackageId());
        response.setBillingType(subscription.getBillingType());
        response.setCommissionPercent(subscription.getCommissionPercent());
        response.setStartDate(subscription.getStartDate());
        response.setEndDate(subscription.getEndDate());
        response.setMonthlyPrice(subscription.getMonthlyPrice());
        response.setMaxUsers(subscription.getMaxUsers());
        response.setMaxProducts(subscription.getMaxProducts());
        response.setOfflineEnabled(subscription.isOfflineEnabled());
        response.setReportsEnabled(subscription.isReportsEnabled());
        response.setApiAccessEnabled(subscription.isApiAccessEnabled());
        response.setCreatedAt(subscription.getCreatedAt());
        response.setUpdatedAt(subscription.getUpdatedAt());
        response.setPaygAccrued(tenantSubscriptionService.paygAccrued(
                response.getTenantId(), subscription));
        response.setPaygOwed(tenantSubscriptionService.paygOwed(
                response.getTenantId(), subscription));
        return response;
    }
}
