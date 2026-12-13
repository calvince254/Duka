package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSubscriptionResponse {

    private Long tenantId;
    private String tenantName;
    private Long packageId;
    private String packageName;
    private BillingType billingType;
    private Subscription.SubscriptionStatus status;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private BigDecimal commissionPercent;
    private BigDecimal monthlyPrice;
    private boolean locked;
    private boolean inGrace;
    private Integer graceDays;
    private LocalDateTime graceEndsAt;
    private Long daysLeft;
    private String lockMessage;
    private String noticeLevel;
    private String notice;
    private List<SubscriptionPackageResponse> packages;
    private PaymentRequestResponse pendingRequest;
    private BigDecimal paygAccrued;
    private BigDecimal paygOwed;
}
