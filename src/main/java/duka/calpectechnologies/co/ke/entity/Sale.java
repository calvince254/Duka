package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Filter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;



@Entity
@Table(name = "sales",
    uniqueConstraints = @UniqueConstraint(name = "uk_sales_tenant_reference",
        columnNames = {"tenant_id", "reference_number"}),
    indexes = {
        @Index(name = "idx_sale_tenant", columnList = "tenant_id"),
        @Index(name = "idx_sale_user", columnList = "user_id"),
        @Index(name = "idx_sale_created", columnList = "tenant_id, created_at")
    })
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "tax_amount", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(name = "platform_commission", precision = 14, scale = 4)
    @Builder.Default
    private BigDecimal platformCommission = BigDecimal.ZERO;

    @Column(name = "payment_method", nullable = false, length = 20)
    @Builder.Default
    private String paymentMethod = "CASH";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private SaleStatus status = SaleStatus.COMPLETED;

    @Column(name = "reference_number", length = 50)
    private String referenceNumber;

    @Column(name = "device_id", length = 100)
    private String deviceId;

    @Column(length = 500)
    private String notes;

    @Column(name = "customer_name", length = 200)
    private String customerName;

    @Column(name = "customer_email", length = 200)
    private String customerEmail;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<SaleLineItem> lineItems = new ArrayList<>();

    // Which stock batches paid for this sale, so refunds restore the right lots.
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<SaleLotAllocation> lotAllocations = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        // Offline sales keep the time they happened on the device.
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (referenceNumber == null) {
            referenceNumber = generateReferenceNumber();
        }
    }

    public static String generateReferenceNumber() {
        return "S" + System.currentTimeMillis() + "-"
                + java.util.UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    public String getReceiptNumber() {
        return referenceNumber;
    }

    public BigDecimal getTotalAmount() {
        return total;
    }

    public LocalDateTime getSaleTime() {
        return createdAt;
    }

    public enum SaleStatus {
        COMPLETED,
        REFUNDED,
        VOIDED
    }
}
