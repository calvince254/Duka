package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequestResponse {

    private Long id;
    private Long tenantId;
    private String tenantName;
    private Long packageId;
    private String packageName;
    private BillingType billingType;
    private BigDecimal amount;
    private SubscriptionPaymentRequest.RequestStatus status;
    private SubscriptionPaymentRequest.RequestKind kind;
    private String billingPeriod;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String note;
    private String requestedByName;
    private LocalDateTime createdAt;
    private String resolvedByName;
    private LocalDateTime resolvedAt;

    public static PaymentRequestResponse from(SubscriptionPaymentRequest request, BillingType billingType) {
        return PaymentRequestResponse.builder()
                .id(request.getId())
                .tenantId(request.getTenantId())
                .tenantName(request.getTenantName())
                .packageId(request.getPackageId())
                .packageName(request.getPackageName())
                .billingType(billingType)
                .amount(request.getAmount())
                .status(request.getStatus())
                .kind(request.getKind())
                .billingPeriod(request.getBillingPeriod())
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .note(request.getNote())
                .requestedByName(request.getRequestedByName())
                .createdAt(request.getCreatedAt())
                .resolvedByName(request.getResolvedByName())
                .resolvedAt(request.getResolvedAt())
                .build();
    }
}
