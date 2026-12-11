package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public class PurchaseOrderRequest {
    
    @NotBlank(message = "Supplier name is required")
    @Size(max = 100, message = "Supplier name must be at most 100 characters")
    private String supplierName;
    
    @NotBlank(message = "Supplier phone is required")
    @Size(max = 30, message = "Supplier phone must be at most 30 characters")
    private String supplierContact;
    
    private LocalDate expectedDeliveryDate;
    
    @Size(max = 500, message = "Notes must be at most 500 characters")
    private String notes;
    
    @NotEmpty(message = "At least one line item is required")
    @Valid
    private List<PurchaseOrderLineItemRequest> lineItems;
    
    // Getters and Setters
    public String getSupplierName() {
        return supplierName;
    }
    
    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }
    
    public String getSupplierContact() {
        return supplierContact;
    }
    
    public void setSupplierContact(String supplierContact) {
        this.supplierContact = supplierContact;
    }
    
    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }
    
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) {
        this.expectedDeliveryDate = expectedDeliveryDate;
    }
    
    public String getNotes() {
        return notes;
    }
    
    public void setNotes(String notes) {
        this.notes = notes;
    }
    
    public List<PurchaseOrderLineItemRequest> getLineItems() {
        return lineItems;
    }
    
    public void setLineItems(List<PurchaseOrderLineItemRequest> lineItems) {
        this.lineItems = lineItems;
    }
}
