package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Filter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_lots", indexes = {
    @Index(name = "idx_stock_lot_tenant_product", columnList = "tenant_id, product_id"),
    @Index(name = "idx_stock_lot_created", columnList = "tenant_id, product_id, created_at")
})
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockLot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** Units added to stock by this restock, in the product's selling unit. */
    @Column(name = "quantity_received", nullable = false)
    private Integer quantityReceived;

    @Column(name = "quantity_remaining", nullable = false)
    private Integer quantityRemaining;

    /** Purchase cost per selling unit (bulk price divided by converted units). */
    @Column(name = "unit_cost", precision = 12, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "selling_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal sellingPrice;

    @Column(length = 255)
    private String note;

    @Column(name = "supplier_name", length = 100)
    private String supplierName;

    @Column(name = "supplier_phone", length = 30)
    private String supplierPhone;

    /** Tenant-scoped relative path of the uploaded receipt, e.g. "7/uuid.pdf". */
    @Column(name = "receipt_path", length = 255)
    private String receiptPath;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
