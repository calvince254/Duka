package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A unit of stock held for a seller's open cart. Quantity stays in the product
 * until checkout; reservations only hide it from other sellers.
 */
@Entity
@Table(name = "stock_reservations", indexes = {
        @Index(name = "idx_reservation_tenant", columnList = "tenant_id"),
        @Index(name = "idx_reservation_product", columnList = "tenant_id, product_id"),
        @Index(name = "idx_reservation_cart", columnList = "tenant_id, cart_ref"),
        @Index(name = "idx_reservation_expiry", columnList = "expires_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "cart_ref", nullable = false, length = 80)
    private String cartRef;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    @Column(name = "seller_name", length = 120)
    private String sellerName;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", length = 200)
    private String productName;

    @Column(nullable = false)
    private Integer quantity;

    // The price this cart line sells at; stock at other prices cannot fill it.
    @Column(name = "unit_price", precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
