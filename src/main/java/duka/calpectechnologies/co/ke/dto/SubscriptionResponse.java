package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class SubscriptionResponse {
    
    private Long id;
    private Long tenantId;
    private String tenantName;
    private Subscription.PlanType planType;
    private Subscription.SubscriptionStatus status;
    private Long packageId;
    private BillingType billingType;
    private BigDecimal commissionPercent;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private BigDecimal monthlyPrice;
    private int maxUsers;
    private int maxProducts;
    private boolean offlineEnabled;
    private boolean reportsEnabled;
    private boolean apiAccessEnabled;
    private BigDecimal paygAccrued;
    private BigDecimal paygOwed;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public Long getTenantId() {
        return tenantId;
    }
    
    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }
    
    public String getTenantName() {
        return tenantName;
    }
    
    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }
    
    public Subscription.PlanType getPlanType() {
        return planType;
    }
    
    public void setPlanType(Subscription.PlanType planType) {
        this.planType = planType;
    }
    
    public Subscription.SubscriptionStatus getStatus() {
        return status;
    }
    
    public void setStatus(Subscription.SubscriptionStatus status) {
        this.status = status;
    }
    
    public Long getPackageId() {
        return packageId;
    }
    
    public void setPackageId(Long packageId) {
        this.packageId = packageId;
    }
    
    public BillingType getBillingType() {
        return billingType;
    }
    
    public void setBillingType(BillingType billingType) {
        this.billingType = billingType;
    }
    
    public BigDecimal getCommissionPercent() {
        return commissionPercent;
    }
    
    public void setCommissionPercent(BigDecimal commissionPercent) {
        this.commissionPercent = commissionPercent;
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
    
    public BigDecimal getMonthlyPrice() {
        return monthlyPrice;
    }
    
    public void setMonthlyPrice(BigDecimal monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }
    
    public int getMaxUsers() {
        return maxUsers;
    }
    
    public void setMaxUsers(int maxUsers) {
        this.maxUsers = maxUsers;
    }
    
    public int getMaxProducts() {
        return maxProducts;
    }
    
    public void setMaxProducts(int maxProducts) {
        this.maxProducts = maxProducts;
    }
    
    public boolean isOfflineEnabled() {
        return offlineEnabled;
    }
    
    public void setOfflineEnabled(boolean offlineEnabled) {
        this.offlineEnabled = offlineEnabled;
    }
    
    public boolean isReportsEnabled() {
        return reportsEnabled;
    }
    
    public void setReportsEnabled(boolean reportsEnabled) {
        this.reportsEnabled = reportsEnabled;
    }
    
    public boolean isApiAccessEnabled() {
        return apiAccessEnabled;
    }
    
    public void setApiAccessEnabled(boolean apiAccessEnabled) {
        this.apiAccessEnabled = apiAccessEnabled;
    }
    
    public BigDecimal getPaygAccrued() {
        return paygAccrued;
    }
    
    public void setPaygAccrued(BigDecimal paygAccrued) {
        this.paygAccrued = paygAccrued;
    }
    
    public BigDecimal getPaygOwed() {
        return paygOwed;
    }
    
    public void setPaygOwed(BigDecimal paygOwed) {
        this.paygOwed = paygOwed;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
