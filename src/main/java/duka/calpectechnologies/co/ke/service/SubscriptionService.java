package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.SubscriptionRequest;
import duka.calpectechnologies.co.ke.dto.SubscriptionResponse;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubscriptionService {
    
    private final SubscriptionRepository subscriptionRepository;
    private final TenantRepository tenantRepository;
    private final SubscriptionPackageRepository packageRepository;
    
    public SubscriptionService(SubscriptionRepository subscriptionRepository,
                                TenantRepository tenantRepository,
                                SubscriptionPackageRepository packageRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.tenantRepository = tenantRepository;
        this.packageRepository = packageRepository;
    }
    
    public Page<SubscriptionResponse> getAllSubscriptions(Pageable pageable) {
        return subscriptionRepository.findAll(pageable)
                .map(this::toResponse);
    }
    
    public Page<SubscriptionResponse> getSubscriptionsByPlan(Subscription.PlanType planType, Pageable pageable) {
        return subscriptionRepository.findByPlanType(planType, pageable)
                .map(this::toResponse);
    }
    
    public SubscriptionResponse getSubscriptionByTenantId(Long tenantId) {
        return subscriptionRepository.findByTenantId(tenantId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found for tenant: " + tenantId));
    }
    
    public SubscriptionResponse getSubscriptionById(Long id) {
        return subscriptionRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
    }
    
    @Transactional
    public SubscriptionResponse createSubscription(SubscriptionRequest request) {
        Tenant tenant = tenantRepository.findById(request.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + request.getTenantId()));
        
        // Check if tenant already has an active subscription
        subscriptionRepository.findByTenantIdAndStatus(request.getTenantId(), Subscription.SubscriptionStatus.ACTIVE)
                .ifPresent(s -> {
                    throw new BadRequestException("Tenant already has an active subscription");
                });
        
        Subscription subscription = Subscription.builder()
                .tenant(tenant)
                .planType(request.getPlanType())
                .status(Subscription.SubscriptionStatus.ACTIVE)
                .startDate(request.getStartDate() != null ? request.getStartDate() : LocalDateTime.now())
                .endDate(request.getEndDate())
                .build();
        
        applyPlanDefaults(subscription);
        
        return toResponse(subscriptionRepository.save(subscription));
    }
    
    @Transactional
    public SubscriptionResponse updateSubscription(Long id, SubscriptionRequest request) {
        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
        
        if (request.getPlanType() != null && !request.getPlanType().equals(subscription.getPlanType())) {
            subscription.setPlanType(request.getPlanType());
            applyPlanDefaults(subscription);
        }
        
        if (request.getEndDate() != null) {
            subscription.setEndDate(request.getEndDate());
        }
        
        return toResponse(subscriptionRepository.save(subscription));
    }
    
    @Transactional
    public SubscriptionResponse activateSubscription(Long id) {
        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
        
        subscription.setStatus(Subscription.SubscriptionStatus.ACTIVE);
        return toResponse(subscriptionRepository.save(subscription));
    }
    
    @Transactional
    public SubscriptionResponse suspendSubscription(Long id) {
        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
        
        subscription.setStatus(Subscription.SubscriptionStatus.SUSPENDED);
        return toResponse(subscriptionRepository.save(subscription));
    }
    
    @Transactional
    public SubscriptionResponse cancelSubscription(Long id) {
        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + id));
        
        subscription.setStatus(Subscription.SubscriptionStatus.CANCELLED);
        return toResponse(subscriptionRepository.save(subscription));
    }
    
    public List<SubscriptionResponse> getExpiringSubscriptions(int daysAhead) {
        LocalDateTime expirationDate = LocalDateTime.now().plusDays(daysAhead);
        return subscriptionRepository.findExpiringSubscriptions(expirationDate)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional
    public int processExpiredSubscriptions() {
        LocalDateTime now = LocalDateTime.now();
        List<Subscription> expired = subscriptionRepository.findExpiredSubscriptions(now).stream()
                .filter(subscription -> subscription.isLockedAt(now, graceDaysFor(subscription)))
                .toList();
        expired.forEach(s -> s.setStatus(Subscription.SubscriptionStatus.EXPIRED));
        subscriptionRepository.saveAll(expired);
        return expired.size();
    }

    private int graceDaysFor(Subscription subscription) {
        if (subscription.getPackageId() == null) {
            return 3;
        }
        return packageRepository.findById(subscription.getPackageId())
                .map(pkg -> pkg.getGraceDays() != null ? Math.max(0, pkg.getGraceDays()) : 3)
                .orElse(3);
    }
    
    public long countByStatus(Subscription.SubscriptionStatus status) {
        return subscriptionRepository.countByStatus(status);
    }
    
    @Transactional
    public Subscription createDefaultSubscriptionForTenant(Tenant tenant) {
        Subscription subscription = Subscription.builder()
                .tenant(tenant)
                .planType(Subscription.PlanType.TRIAL)
                .status(Subscription.SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(14)) // 14-day trial
                .build();
        
        applyPlanDefaults(subscription);
        
        return subscriptionRepository.save(subscription);
    }
    
    private void applyPlanDefaults(Subscription subscription) {
        switch (subscription.getPlanType()) {
            case TRIAL:
                subscription.setMaxUsers(2);
                subscription.setMaxProducts(50);
                subscription.setMonthlyPrice(BigDecimal.ZERO);
                subscription.setOfflineEnabled(true);
                subscription.setReportsEnabled(false);
                subscription.setApiAccessEnabled(false);
                break;
            case BASIC:
                subscription.setMaxUsers(5);
                subscription.setMaxProducts(500);
                subscription.setMonthlyPrice(new BigDecimal("1999.00"));
                subscription.setOfflineEnabled(true);
                subscription.setReportsEnabled(true);
                subscription.setApiAccessEnabled(false);
                break;
            case PROFESSIONAL:
                subscription.setMaxUsers(20);
                subscription.setMaxProducts(5000);
                subscription.setMonthlyPrice(new BigDecimal("4999.00"));
                subscription.setOfflineEnabled(true);
                subscription.setReportsEnabled(true);
                subscription.setApiAccessEnabled(true);
                break;
            case ENTERPRISE:
                subscription.setMaxUsers(-1); // unlimited
                subscription.setMaxProducts(-1); // unlimited
                subscription.setMonthlyPrice(new BigDecimal("9999.00"));
                subscription.setOfflineEnabled(true);
                subscription.setReportsEnabled(true);
                subscription.setApiAccessEnabled(true);
                break;
        }
    }
    
    private SubscriptionResponse toResponse(Subscription subscription) {
        SubscriptionResponse response = new SubscriptionResponse();
        response.setId(subscription.getId());
        response.setTenantId(subscription.getTenant().getId());
        response.setTenantName(subscription.getTenant().getName());
        response.setPlanType(subscription.getPlanType());
        response.setStatus(subscription.getStatus());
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
        return response;
    }
}
