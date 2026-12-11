package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.BillingType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class SubscriptionPackageRequest {

    @Size(max = 30, message = "Code must be at most 30 characters")
    private String code;

    @NotBlank(message = "Package name is required")
    @Size(max = 80, message = "Package name must be at most 80 characters")
    private String name;

    @NotNull(message = "Billing type is required")
    private BillingType billingType;

    private BigDecimal price;

    private BigDecimal commissionPercent;

    private Integer durationMonths;

    private Integer durationDays;

    private Integer graceDays;

    @Size(max = 200, message = "Description must be at most 200 characters")
    private String description;

    private Boolean active;

    private Integer sortOrder;
}
