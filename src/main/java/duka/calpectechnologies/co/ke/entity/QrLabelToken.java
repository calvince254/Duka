package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Filter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A QR token tied to one product at one selling price. Printed labels use this
 * token so scanning resolves both the product and the price it was labeled at.
 */
@Entity
@Table(name = "qr_label_tokens", uniqueConstraints = {
    @UniqueConstraint(name = "uk_qr_label_product_price", columnNames = {"tenant_id", "product_id", "selling_price"})
}, indexes = {
    @Index(name = "idx_qr_label_token", columnList = "qr_token", unique = true)
})
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QrLabelToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "selling_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal sellingPrice;

    @Column(name = "qr_token", length = 26, nullable = false)
    private String qrToken;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
