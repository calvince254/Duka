package duka.calpectechnologies.co.ke.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PlatformAnalyticsResponse(
        LocalDate from,
        LocalDate to,
        BigDecimal paymentTotal,
        long paymentCount,
        BigDecimal salesTotal,
        long salesCount,
        BigDecimal commissionTotal,
        List<TenantUsage> tenants,
        List<PaymentRow> payments
) {
    public record TenantUsage(
            Long tenantId,
            String tenantName,
            boolean active,
            String packageName,
            String billingType,
            String subscriptionStatus,
            LocalDateTime endDate,
            long users,
            long sellers,
            long products,
            long salesCount,
            BigDecimal salesTotal,
            BigDecimal commission,
            LocalDateTime lastSaleAt,
            long paymentCount,
            BigDecimal paymentTotal
    ) {}

    public record PaymentRow(
            Long id,
            Long tenantId,
            String tenantName,
            String kind,
            String packageName,
            BigDecimal amount,
            LocalDateTime resolvedAt,
            String resolvedByName
    ) {}
}
