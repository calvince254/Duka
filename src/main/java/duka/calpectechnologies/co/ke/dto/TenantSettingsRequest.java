package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.TenantSettings;
import jakarta.validation.constraints.Size;

public class TenantSettingsRequest {
    
    private TenantSettings.SyncMode syncMode;
    
    @Size(max = 100, message = "Currency must be at most 100 characters")
    private String currency;
    
    @Size(max = 100, message = "Timezone must be at most 100 characters")
    private String timezone;
    
    private Boolean lowStockAlertEnabled;
    
    private Integer lowStockThreshold;
    
    private Boolean emailReceiptsEnabled;
    
    @Size(max = 500, message = "Receipt header must be at most 500 characters")
    private String receiptHeader;
    
    @Size(max = 200, message = "Business name must be at most 200 characters")
    private String businessName;
    
    @Size(max = 200, message = "Business phone must be at most 200 characters")
    private String businessPhone;
    
    @Size(max = 500, message = "Business address must be at most 500 characters")
    private String businessAddress;
    
    private java.util.List<duka.calpectechnologies.co.ke.dto.ShopLocation> businessLocations;

    @Size(max = 5, message = "Choose at most 5 shop types")
    private java.util.List<String> businessTypes;
    
    @Size(max = 100, message = "Tax ID must be at most 100 characters")
    private String taxId;
    
    private java.math.BigDecimal taxRate;
    
    // Getters and Setters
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
    
    public Boolean getLowStockAlertEnabled() {
        return lowStockAlertEnabled;
    }
    
    public void setLowStockAlertEnabled(Boolean lowStockAlertEnabled) {
        this.lowStockAlertEnabled = lowStockAlertEnabled;
    }
    
    public Integer getLowStockThreshold() {
        return lowStockThreshold;
    }
    
    public void setLowStockThreshold(Integer lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }
    
    public Boolean getEmailReceiptsEnabled() {
        return emailReceiptsEnabled;
    }
    
    public void setEmailReceiptsEnabled(Boolean emailReceiptsEnabled) {
        this.emailReceiptsEnabled = emailReceiptsEnabled;
    }
    
    public String getReceiptHeader() {
        return receiptHeader;
    }
    
    public void setReceiptHeader(String receiptHeader) {
        this.receiptHeader = receiptHeader;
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
    
    public java.math.BigDecimal getTaxRate() {
        return taxRate;
    }
    
    public void setTaxRate(java.math.BigDecimal taxRate) {
        this.taxRate = taxRate;
    }
}
