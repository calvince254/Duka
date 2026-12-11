package duka.calpectechnologies.co.ke.dto;

import java.util.List;

public class StockValidationResponse {
    
    private boolean valid;
    private List<StockValidationItem> items;
    
    public boolean isValid() {
        return valid;
    }
    
    public void setValid(boolean valid) {
        this.valid = valid;
    }
    
    public List<StockValidationItem> getItems() {
        return items;
    }
    
    public void setItems(List<StockValidationItem> items) {
        this.items = items;
    }
    
    public static class StockValidationItem {
        
        private Long productId;
        private String productName;
        private int requestedQuantity;
        private int availableQuantity;
        private boolean available;
        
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
        
        public boolean isAvailable() {
            return available;
        }
        
        public void setAvailable(boolean available) {
            this.available = available;
        }
    }
}
