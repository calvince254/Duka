package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantLicenseResponse {

    private Long tenantId;
    private String tenantName;
    private boolean tenantActive;
    private Long packageId;
    private String packageName;
    private BillingType billingType;
    private Subscription.SubscriptionStatus status;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private BigDecimal commissionPercent;
    private boolean locked;
    private boolean inGrace;
    private Integer graceDays;
    private Long daysLeft;
    private BigDecimal paygAccrued;
    private BigDecimal paygOwed;
}
