package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.Subscription;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class SubscriptionRequest {
    
    @NotNull(message = "Tenant ID is required")
    private Long tenantId;
    
    @NotNull(message = "Plan type is required")
    private Subscription.PlanType planType;
    
    private LocalDateTime startDate;
    
    private LocalDateTime endDate;
    
    // Getters and Setters
    public Long getTenantId() {
        return tenantId;
    }
    
    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }
    
    public Subscription.PlanType getPlanType() {
        return planType;
    }
    
    public void setPlanType(Subscription.PlanType planType) {
        this.planType = planType;
    }
    
    public LocalDateTime getStartDate() {
        return startDate;
    }
    
    public void setStartDate(LocalDateTime startDate) {
        this.startDate = startDate;
    }
    
    public LocalDateTime getEndDate() {
        return endDate;
    }
    
    public void setEndDate(LocalDateTime endDate) {
        this.endDate = endDate;
    }
}
