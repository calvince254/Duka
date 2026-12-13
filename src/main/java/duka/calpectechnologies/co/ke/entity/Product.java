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
@Table(name = "products", indexes = {
    @Index(name = "idx_product_tenant", columnList = "tenant_id"),
    @Index(name = "idx_product_qr_code", columnList = "qr_code_value"),
    @Index(name = "idx_product_category", columnList = "tenant_id, category"),
    @Index(name = "idx_product_name", columnList = "tenant_id, name")
})
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false)
    private String name;

    @Column
    private String category;

    @Column
    private String type;

    // Variant grouping (e.g. "Cooking oil" with variants "Salad / 500ml"); null for simple products.
    @Column(name = "group_name", length = 100)
    private String groupName;

    @Column(name = "variant_attributes", length = 255)
    private String variantAttributes;

    @Column(unique = true, length = 50)
    private String sku;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "cost_price", precision = 10, scale = 2)
    private BigDecimal costPrice;

    // Wholesale is optional per product/variant; it only applies once a cart
    // line for this product reaches the minimum quantity.
    @Column(name = "wholesale_enabled", nullable = false)
    @Builder.Default
    private boolean wholesaleEnabled = false;

    @Column(name = "wholesale_min_qty")
    private Integer wholesaleMinQty;

    @Column(name = "wholesale_price", precision = 10, scale = 2)
    private BigDecimal wholesalePrice;

    @Column(name = "stock_qty", nullable = false)
    @Builder.Default
    private Integer quantity = 0;

    // Selling unit label for stock (e.g. "pcs", "g"); quantities are kept in this unit.
    @Column(length = 20)
    private String unit;

    // True once the product has been restocked at least once; inventory only lists these.
    // Null means the row predates the products/inventory split and must be migrated.
    @Column
    private Boolean stocked;

    @Column(name = "qr_code_value", nullable = false, unique = true, length = 120)
    private String qrCodeValue;

    @Column(name = "qr_labeled_qty", nullable = false)
    @Builder.Default
    private Integer qrLabeledQty = 0;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    // Opt-in flag: only products marked online are shown on the tenant's public store.
    @Column(name = "is_online")
    @Builder.Default
    private Boolean online = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(active);
    }
}
