package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tenant_settings")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSettings {

    @Id
    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "low_stock_threshold", nullable = false)
    @Builder.Default
    private Integer lowStockThreshold = 10;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "KES";

    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 4)
    @Builder.Default
    private BigDecimal taxRate = new BigDecimal("0.16"); // 16% VAT

    @Column(name = "business_name", length = 200)
    private String businessName;

    @Column(name = "business_address", length = 500)
    private String businessAddress;

    // JSON array of {name, address} for every physical shop the owner lists.
    @Column(name = "business_locations", length = 2000)
    private String businessLocations;

    // JSON array of catalog shop types (max five); used by the public directory filter.
    @Column(name = "business_types", length = 1000)
    private String businessTypes;

    @Column(name = "business_phone", length = 50)
    private String businessPhone;

    @Column(name = "business_email", length = 100)
    private String businessEmail;

    @Column(name = "tax_id", length = 50)
    private String taxId;

    @Column(name = "receipt_header", length = 500)
    private String receiptHeader;

    @Column(name = "receipt_footer", length = 500)
    private String receiptFooter;

    // Sync mode: SINGLE_SELLER, MULTI_SELLER_REALTIME, MULTI_SELLER_OPTIMISTIC
    @Enumerated(EnumType.STRING)
    @Column(name = "sync_mode", nullable = false, length = 30)
    @Builder.Default
    private SyncMode syncMode = SyncMode.SINGLE_SELLER;

    @Column(name = "sync_interval_minutes")
    @Builder.Default
    private Integer syncIntervalMinutes = 60; // For single-seller mode

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum SyncMode {
        SINGLE_SELLER,
        MULTI_SELLER_REALTIME,
        MULTI_SELLER_OPTIMISTIC
    }
}
