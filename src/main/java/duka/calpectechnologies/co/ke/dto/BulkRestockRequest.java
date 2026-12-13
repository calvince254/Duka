package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Restocks several variants of a product group in a single submission.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkRestockRequest {

    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<Item> items;

    @Size(max = 255, message = "Note must not exceed 255 characters")
    private String note;

    // Supplier details apply to every batch created by this submission.
    @Size(max = 100, message = "Seller name must not exceed 100 characters")
    private String supplierName;

    @Size(max = 30, message = "Seller phone must not exceed 30 characters")
    private String supplierPhone;

    @Size(max = 255, message = "Receipt path is invalid")
    private String receiptPath;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Item {

        @NotNull(message = "Product is required")
        private Long productId;

        @NotNull(message = "Quantity received is required")
        @Min(value = 1, message = "Quantity received must be at least 1")
        private Integer quantity;

        @NotNull(message = "Selling price is required")
        @DecimalMin(value = "0.01", message = "Selling price must be greater than 0")
        private BigDecimal price;

        @NotNull(message = "Buying price is required")
        @DecimalMin(value = "0.01", message = "Buying price must be greater than 0")
        private BigDecimal costPrice;

        private Boolean applyToAllStock;

        private Boolean allowWholesale;

        @Min(value = 2, message = "Wholesale minimum quantity must be at least 2")
        private Integer wholesaleMinQty;

        @DecimalMin(value = "0.01", message = "Wholesale price must be greater than 0")
        private BigDecimal wholesalePrice;
    }
}
