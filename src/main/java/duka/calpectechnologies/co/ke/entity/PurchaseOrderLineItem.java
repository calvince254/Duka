package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "purchase_order_line_items", indexes = {
    @Index(name = "idx_po_line_order", columnList = "purchase_order_id"),
    @Index(name = "idx_po_line_product", columnList = "product_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrderLineItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "qty_ordered", nullable = false)
    private Integer orderedQuantity;

    @Column(name = "qty_received")
    @Builder.Default
    private Integer receivedQuantity = 0;

    @Column(name = "unit_cost", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitCost;

    // Selling price this batch will carry once the order is received as stock.
    @Column(name = "selling_price", precision = 10, scale = 2)
    private BigDecimal sellingPrice;
}
