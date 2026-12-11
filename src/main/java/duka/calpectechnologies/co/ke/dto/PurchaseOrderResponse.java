package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.PurchaseOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PurchaseOrderResponse {
    
    private Long id;
    private String referenceNumber;
    private String supplierName;
    private String supplierContact;
    private PurchaseOrder.PurchaseOrderStatus status;
    private LocalDateTime createdAt;
    private LocalDate expectedDeliveryDate;
    private LocalDateTime receivedAt;
    private String notes;
    private Long createdBy;
    private Long receivedBy;
    private List<PurchaseOrderLineItemResponse> lineItems;
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getReferenceNumber() {
        return referenceNumber;
    }
    
    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }
    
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
    
    public PurchaseOrder.PurchaseOrderStatus getStatus() {
        return status;
    }
    
    public void setStatus(PurchaseOrder.PurchaseOrderStatus status) {
        this.status = status;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }
    
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) {
        this.expectedDeliveryDate = expectedDeliveryDate;
    }
    
    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }
    
    public void setReceivedAt(LocalDateTime receivedAt) {
        this.receivedAt = receivedAt;
    }
    
    public String getNotes() {
        return notes;
    }
    
    public void setNotes(String notes) {
        this.notes = notes;
    }
    
    public Long getCreatedBy() {
        return createdBy;
    }
    
    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }
    
    public Long getReceivedBy() {
        return receivedBy;
    }
    
    public void setReceivedBy(Long receivedBy) {
        this.receivedBy = receivedBy;
    }
    
    public List<PurchaseOrderLineItemResponse> getLineItems() {
        return lineItems;
    }
    
    public void setLineItems(List<PurchaseOrderLineItemResponse> lineItems) {
        this.lineItems = lineItems;
    }
}
