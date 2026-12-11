package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Filter;

import java.time.LocalDateTime;

/**
 * Product photo. Each product keeps at most three photos, one per slot
 * (position 1-3); exactly one of them is the primary photo shown in lists.
 */
@Entity
@Table(name = "product_images", uniqueConstraints = {
    @UniqueConstraint(name = "uk_product_image_position", columnNames = {"product_id", "position"})
}, indexes = {
    @Index(name = "idx_product_image_tenant_product", columnList = "tenant_id, product_id")
})
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** Tenant-scoped relative path of the full image, e.g. "7/42/uuid.jpg". */
    @Column(name = "image_path", nullable = false, length = 255)
    private String imagePath;

    /** Tenant-scoped relative path of the thumbnail, e.g. "7/42/uuid_thumb.jpg". */
    @Column(name = "thumb_path", nullable = false, length = 255)
    private String thumbPath;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private boolean primary = false;

    /** Slot 1-3; unique per product. */
    @Column(nullable = false)
    private Integer position;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
