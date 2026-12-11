package duka.calpectechnologies.co.ke.dto;

import java.time.LocalDateTime;
import java.util.List;

public class SyncResponse {
    
    private LocalDateTime syncTime;
    private List<ProductResponse> updatedProducts;
    private List<SyncedSaleResult> syncedSales;
    private List<StockConflict> stockConflicts;
    private TenantSettingsResponse settings;
    
    // Getters and Setters
    public LocalDateTime getSyncTime() {
        return syncTime;
    }
    
    public void setSyncTime(LocalDateTime syncTime) {
        this.syncTime = syncTime;
    }
    
    public List<ProductResponse> getUpdatedProducts() {
        return updatedProducts;
    }
    
    public void setUpdatedProducts(List<ProductResponse> updatedProducts) {
        this.updatedProducts = updatedProducts;
    }
    
    public List<SyncedSaleResult> getSyncedSales() {
        return syncedSales;
    }
    
    public void setSyncedSales(List<SyncedSaleResult> syncedSales) {
        this.syncedSales = syncedSales;
    }
    
    public List<StockConflict> getStockConflicts() {
        return stockConflicts;
    }
    
    public void setStockConflicts(List<StockConflict> stockConflicts) {
        this.stockConflicts = stockConflicts;
    }
    
    public TenantSettingsResponse getSettings() {
        return settings;
    }
    
    public void setSettings(TenantSettingsResponse settings) {
        this.settings = settings;
    }
    
    public static class SyncedSaleResult {
        
        private String offlineId;
        private Long serverId;
        private boolean success;
        private String error;
        
        public String getOfflineId() {
            return offlineId;
        }
        
        public void setOfflineId(String offlineId) {
            this.offlineId = offlineId;
        }
        
        public Long getServerId() {
            return serverId;
        }
        
        public void setServerId(Long serverId) {
            this.serverId = serverId;
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public void setSuccess(boolean success) {
            this.success = success;
        }
        
        public String getError() {
            return error;
        }
        
        public void setError(String error) {
            this.error = error;
        }
    }
    
    public static class StockConflict {
        
        private Long productId;
        private String productName;
        private int requestedQuantity;
        private int availableQuantity;
        private String offlineSaleId;
        
        public Long getProductId() {
            return productId;
        }
        
        public void setProductId(Long productId) {
            this.productId = productId;
        }
        
        public String getProductName() {
            return productName;
        }
        
        public void setProductName(String productName) {
            this.productName = productName;
        }
        
        public int getRequestedQuantity() {
            return requestedQuantity;
        }
        
        public void setRequestedQuantity(int requestedQuantity) {
            this.requestedQuantity = requestedQuantity;
        }
        
        public int getAvailableQuantity() {
            return availableQuantity;
        }
        
        public void setAvailableQuantity(int availableQuantity) {
            this.availableQuantity = availableQuantity;
        }
        
        public String getOfflineSaleId() {
            return offlineSaleId;
        }
        
        public void setOfflineSaleId(String offlineSaleId) {
            this.offlineSaleId = offlineSaleId;
        }
    }
}
