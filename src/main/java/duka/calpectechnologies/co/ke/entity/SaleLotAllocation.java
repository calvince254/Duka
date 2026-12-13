package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Filter;

import java.math.BigDecimal;

/**
 * Remembers which stock batch (or legacy unbatched stock) paid for a sale
 * line, so a refund puts the units back into the same batch they came from.
 */
@Entity
@Table(name = "sale_lot_allocations", indexes = {
    @Index(name = "idx_sale_allocation_sale", columnList = "tenant_id, sale_id"),
    @Index(name = "idx_sale_allocation_lot", columnList = "stock_lot_id")
})
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleLotAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    // Null means stock that predates batches (legacy rollup-only units).
    @Column(name = "stock_lot_id")
    private Long stockLotId;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;
}
