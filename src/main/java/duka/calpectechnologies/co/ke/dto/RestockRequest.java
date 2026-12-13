package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RestockRequest {

    @NotNull(message = "Quantity received is required")
    @Min(value = 1, message = "Quantity received must be at least 1")
    private Integer quantity;

    // Selling price (VAT inclusive); required before a product can hold stock.
    @NotNull(message = "Selling price is required")
    @DecimalMin(value = "0.01", message = "Selling price must be greater than 0")
    private BigDecimal price;

    // Buying price per unit (derived from the total paid for bulk purchases).
    @NotNull(message = "Buying price is required")
    @DecimalMin(value = "0.01", message = "Buying price must be greater than 0")
    private BigDecimal costPrice;

    // true: the new selling price applies to all stock still on hand;
    // false: only this new batch keeps the new price, older batches keep theirs.
    private Boolean applyToAllStock;

    // Wholesale pricing for this product/variant. null leaves the current
    // setting untouched; false switches wholesale pricing off.
    private Boolean allowWholesale;

    @Min(value = 2, message = "Wholesale minimum quantity must be at least 2")
    private Integer wholesaleMinQty;

    @DecimalMin(value = "0.01", message = "Wholesale price must be greater than 0")
    private BigDecimal wholesalePrice;

    @Size(max = 255, message = "Note must not exceed 255 characters")
    private String note;

    @Size(max = 100, message = "Seller name must not exceed 100 characters")
    private String supplierName;

    @Size(max = 30, message = "Seller phone must not exceed 30 characters")
    private String supplierPhone;

    // Uploaded receipt reference returned by POST /api/inventory/receipts.
    @Size(max = 255, message = "Receipt path is invalid")
    private String receiptPath;
}
