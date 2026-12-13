package duka.calpectechnologies.co.ke.dto;

import java.time.LocalDateTime;
import java.util.List;

public class SyncRequest {
    
    private LocalDateTime lastSyncTime;
    private List<OfflineSaleRequest> offlineSales;
    private List<Long> requestedProductIds;
    
    // Getters and Setters
    public LocalDateTime getLastSyncTime() {
        return lastSyncTime;
    }
    
    public void setLastSyncTime(LocalDateTime lastSyncTime) {
        this.lastSyncTime = lastSyncTime;
    }
    
    public List<OfflineSaleRequest> getOfflineSales() {
        return offlineSales;
    }
    
    public void setOfflineSales(List<OfflineSaleRequest> offlineSales) {
        this.offlineSales = offlineSales;
    }
    
    public List<Long> getRequestedProductIds() {
        return requestedProductIds;
    }
    
    public void setRequestedProductIds(List<Long> requestedProductIds) {
        this.requestedProductIds = requestedProductIds;
    }
    
    public static class OfflineSaleRequest {
        
        private String offlineId;
        private String referenceNumber;
        private LocalDateTime saleTime;
        private String paymentMethod;
        private String customerName;
        private String customerEmail;
        private List<OfflineSaleLineItem> lineItems;
        
        public String getOfflineId() {
            return offlineId;
        }
        
        public void setOfflineId(String offlineId) {
            this.offlineId = offlineId;
        }
        
        public String getReferenceNumber() {
            return referenceNumber;
        }

        public void setReferenceNumber(String referenceNumber) {
            this.referenceNumber = referenceNumber;
        }

        public LocalDateTime getSaleTime() {
            return saleTime;
        }
        
        public void setSaleTime(LocalDateTime saleTime) {
            this.saleTime = saleTime;
        }
        
        public String getPaymentMethod() {
            return paymentMethod;
        }
        
        public void setPaymentMethod(String paymentMethod) {
            this.paymentMethod = paymentMethod;
        }
        
        public String getCustomerName() {
            return customerName;
        }
        
        public void setCustomerName(String customerName) {
            this.customerName = customerName;
        }
        
        public String getCustomerEmail() {
            return customerEmail;
        }
        
        public void setCustomerEmail(String customerEmail) {
            this.customerEmail = customerEmail;
        }
        
        public List<OfflineSaleLineItem> getLineItems() {
            return lineItems;
        }
        
        public void setLineItems(List<OfflineSaleLineItem> lineItems) {
            this.lineItems = lineItems;
        }
    }
    
    public static class OfflineSaleLineItem {
        
        private Long productId;
        private Integer quantity;
        private java.math.BigDecimal unitPrice;
        
        public Long getProductId() {
            return productId;
        }
        
        public void setProductId(Long productId) {
            this.productId = productId;
        }
        
        public Integer getQuantity() {
            return quantity;
        }
        
        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }
        
        public java.math.BigDecimal getUnitPrice() {
            return unitPrice;
        }
        
        public void setUnitPrice(java.math.BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }
    }
}
