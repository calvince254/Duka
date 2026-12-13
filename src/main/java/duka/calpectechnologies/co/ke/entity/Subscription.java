package duka.calpectechnologies.co.ke.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "subscriptions", indexes = {
    @Index(name = "idx_subscription_tenant", columnList = "tenant_id"),
    @Index(name = "idx_subscription_status", columnList = "status")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, unique = true)
    private Tenant tenant;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_type", nullable = false, length = 20)
    @ColumnDefault("'TRIAL'")
    @Builder.Default
    private PlanType planType = PlanType.TRIAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @ColumnDefault("'TRIAL'")
    @Builder.Default
    private SubscriptionStatus status = SubscriptionStatus.TRIAL;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "monthly_price", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal monthlyPrice = BigDecimal.ZERO;

    @Column(name = "package_id")
    private Long packageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_type", length = 20)
    private BillingType billingType;

    @Column(name = "commission_percent", precision = 7, scale = 4)
    private BigDecimal commissionPercent;

    // Commission refunded after a bill was approved; it pays the next monthly bill.
    @Column(name = "commission_credit", precision = 12, scale = 4)
    @Builder.Default
    private BigDecimal commissionCredit = BigDecimal.ZERO;

    @Column(name = "max_users")
    @Builder.Default
    private int maxUsers = 2;

    @Column(name = "max_products")
    @Builder.Default
    private int maxProducts = 50;

    @Column(name = "offline_enabled")
    @Builder.Default
    private boolean offlineEnabled = true;

    @Column(name = "reports_enabled")
    @Builder.Default
    private boolean reportsEnabled = false;

    @Column(name = "api_access_enabled")
    @Builder.Default
    private boolean apiAccessEnabled = false;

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

    public enum PlanType {
        TRIAL,
        BASIC,
        PROFESSIONAL,
        ENTERPRISE
    }

    public enum SubscriptionStatus {
        TRIAL,
        ACTIVE,
        PAST_DUE,
        SUSPENDED,
        CANCELLED,
        EXPIRED
    }

    public boolean isActive() {
        return status == SubscriptionStatus.TRIAL || status == SubscriptionStatus.ACTIVE;
    }

    public boolean isLocked() {
        if (status == SubscriptionStatus.SUSPENDED
                || status == SubscriptionStatus.CANCELLED
                || status == SubscriptionStatus.EXPIRED) {
            return true;
        }
        return endDate != null && endDate.isBefore(LocalDateTime.now());
    }

    public boolean isLockedAt(LocalDateTime now, int graceDays) {
        if (status == SubscriptionStatus.SUSPENDED
                || status == SubscriptionStatus.CANCELLED
                || status == SubscriptionStatus.EXPIRED) {
            return true;
        }
        return endDate != null && now.isAfter(endDate.plusDays(Math.max(0, graceDays)));
    }

    public boolean isInGraceAt(LocalDateTime now, int graceDays) {
        return endDate != null && now.isAfter(endDate) && !isLockedAt(now, graceDays);
    }
}
