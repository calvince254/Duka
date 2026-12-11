package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class ReceiveOrderRequest {
    
    @NotEmpty(message = "At least one line item is required")
    @Valid
    private List<ReceiveLineItemRequest> lineItems;
    
    private String notes;
    
    // Getters and Setters
    public List<ReceiveLineItemRequest> getLineItems() {
        return lineItems;
    }
    
    public void setLineItems(List<ReceiveLineItemRequest> lineItems) {
        this.lineItems = lineItems;
    }
    
    public String getNotes() {
        return notes;
    }
    
    public void setNotes(String notes) {
        this.notes = notes;
    }
    
    public static class ReceiveLineItemRequest {
        
        private Long lineItemId;
        
        private Integer receivedQuantity;
        
        public Long getLineItemId() {
            return lineItemId;
        }
        
        public void setLineItemId(Long lineItemId) {
            this.lineItemId = lineItemId;
        }
        
        public Integer getReceivedQuantity() {
            return receivedQuantity;
        }
        
        public void setReceivedQuantity(Integer receivedQuantity) {
            this.receivedQuantity = receivedQuantity;
        }
    }
}
