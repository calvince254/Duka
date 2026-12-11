package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPackageResponse {

    private Long id;
    private String code;
    private String name;
    private BillingType billingType;
    private BigDecimal price;
    private BigDecimal commissionPercent;
    private Integer durationMonths;
    private Integer durationDays;
    private Integer graceDays;
    private String description;
    private boolean active;
    private int sortOrder;
    private Long subscriberCount;

    public static SubscriptionPackageResponse from(SubscriptionPackage pkg) {
        return SubscriptionPackageResponse.builder()
                .id(pkg.getId())
                .code(pkg.getCode())
                .name(pkg.getName())
                .billingType(pkg.getBillingType())
                .price(pkg.getPrice())
                .commissionPercent(pkg.getCommissionPercent())
                .durationMonths(pkg.getDurationMonths())
                .durationDays(pkg.getDurationDays())
                .graceDays(pkg.getGraceDays() != null ? pkg.getGraceDays() : 3)
                .description(pkg.getDescription())
                .active(pkg.isActive())
                .sortOrder(pkg.getSortOrder())
                .build();
    }

    public static SubscriptionPackageResponse from(SubscriptionPackage pkg, long subscriberCount) {
        SubscriptionPackageResponse response = from(pkg);
        response.setSubscriberCount(subscriberCount);
        return response;
    }
}
