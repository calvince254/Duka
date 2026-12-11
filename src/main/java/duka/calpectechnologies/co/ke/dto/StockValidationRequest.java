package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public class StockValidationRequest {
    
    private List<StockItem> items;

    // The caller's open cart, so its own reservations are not counted as taken
    private String cartRef;
    
    public List<StockItem> getItems() {
        return items;
    }
    
    public void setItems(List<StockItem> items) {
        this.items = items;
    }

    public String getCartRef() {
        return cartRef;
    }

    public void setCartRef(String cartRef) {
        this.cartRef = cartRef;
    }
    
    public static class StockItem {
        
        @NotNull(message = "Product ID is required")
        private Long productId;
        
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        private Integer quantity;
        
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
    }
}
