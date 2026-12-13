package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class ProductRequest {

    @NotBlank(message = "Product name is required")
    @Size(min = 2, max = 100, message = "Product name must be between 2 and 100 characters")
    private String name;

    @Size(max = 50, message = "Category must not exceed 50 characters")
    private String category;

    @Size(max = 50, message = "Type must not exceed 50 characters")
    private String type;

    // Optional: when blank the service generates a unique SKU from the name.
    @Size(max = 50, message = "SKU must not exceed 50 characters")
    private String sku;

    // Prices move through Inventory restocking; catalog creation may omit them.
    @DecimalMin(value = "0.0", inclusive = false, message = "Price must be greater than 0")
    private BigDecimal price;

    @DecimalMin(value = "0.0", message = "Cost price cannot be negative")
    private BigDecimal costPrice;

    // Stock is no longer set through catalog create/edit; it moves via restocking and sales.
    private Integer quantity;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @Size(max = 100, message = "Group name must not exceed 100 characters")
    private String groupName;

    @Size(max = 255, message = "Variant attributes must not exceed 255 characters")
    private String variantAttributes;

    @Size(max = 20, message = "Unit must not exceed 20 characters")
    private String unit;

    private Boolean active;

    private Boolean online;

    // Wholesale pricing; same rules as restocking. Omitted (null) leaves it unchanged.
    private Boolean allowWholesale;

    private Integer wholesaleMinQty;

    private BigDecimal wholesalePrice;
}
