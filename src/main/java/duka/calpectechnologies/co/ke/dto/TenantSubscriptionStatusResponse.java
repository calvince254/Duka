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
public class TenantSubscriptionStatusResponse {

    private Long tenantId;
    private boolean locked;
    private boolean inGrace;
    private Integer graceDays;
    private LocalDateTime graceEndsAt;
    private String packageName;
    private BillingType billingType;
    private Subscription.SubscriptionStatus status;
    private LocalDateTime endDate;
    private Long daysLeft;
    private BigDecimal commissionPercent;
    private String message;
    private String noticeLevel;
    private String notice;
}
