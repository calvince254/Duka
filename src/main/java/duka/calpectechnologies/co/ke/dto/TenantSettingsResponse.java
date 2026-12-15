package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.TenantSettings;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TenantSettingsResponse {
    
    private Long id;
    private Long tenantId;
    private TenantSettings.SyncMode syncMode;
    private String currency;
    private String timezone;
    private boolean lowStockAlertEnabled;
    private int lowStockThreshold;
    private boolean emailReceiptsEnabled;
    private String receiptHeader;
    private String receiptFooter;
    private String businessName;
    private String businessPhone;
    private String businessAddress;
    private java.util.List<duka.calpectechnologies.co.ke.dto.ShopLocation> businessLocations;
    private java.util.List<String> businessTypes;
    private String taxId;
    private BigDecimal taxRate;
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
    
    public TenantSettings.SyncMode getSyncMode() {
        return syncMode;
    }
    
    public void setSyncMode(TenantSettings.SyncMode syncMode) {
        this.syncMode = syncMode;
    }
    
    public String getCurrency() {
        return currency;
    }
    
    public void setCurrency(String currency) {
        this.currency = currency;
    }
    
    public String getTimezone() {
        return timezone;
    }
    
    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }
    
    public boolean isLowStockAlertEnabled() {
        return lowStockAlertEnabled;
    }
    
    public void setLowStockAlertEnabled(boolean lowStockAlertEnabled) {
        this.lowStockAlertEnabled = lowStockAlertEnabled;
    }
    
    public int getLowStockThreshold() {
        return lowStockThreshold;
    }
    
    public void setLowStockThreshold(int lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }
    
    public boolean isEmailReceiptsEnabled() {
        return emailReceiptsEnabled;
    }
    
    public void setEmailReceiptsEnabled(boolean emailReceiptsEnabled) {
        this.emailReceiptsEnabled = emailReceiptsEnabled;
    }
    
    public String getReceiptHeader() {
        return receiptHeader;
    }
    
    public void setReceiptHeader(String receiptHeader) {
        this.receiptHeader = receiptHeader;
    }
    
    public String getReceiptFooter() {
        return receiptFooter;
    }
    
    public void setReceiptFooter(String receiptFooter) {
        this.receiptFooter = receiptFooter;
    }
    
    public String getBusinessName() {
        return businessName;
    }
    
    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }
    
    public String getBusinessPhone() {
        return businessPhone;
    }
    
    public void setBusinessPhone(String businessPhone) {
        this.businessPhone = businessPhone;
    }
    
    public String getBusinessAddress() {
        return businessAddress;
    }
    
    public void setBusinessAddress(String businessAddress) {
        this.businessAddress = businessAddress;
    }
    
    public java.util.List<duka.calpectechnologies.co.ke.dto.ShopLocation> getBusinessLocations() {
        return businessLocations;
    }
    
    public void setBusinessLocations(java.util.List<duka.calpectechnologies.co.ke.dto.ShopLocation> businessLocations) {
        this.businessLocations = businessLocations;
    }

    public java.util.List<String> getBusinessTypes() {
        return businessTypes;
    }

    public void setBusinessTypes(java.util.List<String> businessTypes) {
        this.businessTypes = businessTypes;
    }
    
    public String getTaxId() {
        return taxId;
    }
    
    public void setTaxId(String taxId) {
        this.taxId = taxId;
    }
    
    public BigDecimal getTaxRate() {
        return taxRate;
    }
    
    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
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
