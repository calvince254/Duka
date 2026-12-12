package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Creates one product row per generated variant. Prices and stock are not part of
 * catalog creation; they are set through Inventory restocking.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductBatchRequest {

    @NotBlank(message = "Product name is required")
    @Size(min = 2, max = 100, message = "Product name must be between 2 and 100 characters")
    private String name;

    @Size(max = 50, message = "Category must not exceed 50 characters")
    private String category;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @Size(max = 20, message = "Unit must not exceed 20 characters")
    private String unit;

    private Boolean active;

    private Boolean online;

    @NotEmpty(message = "At least one variant is required")
    @Valid
    private List<Variant> variants;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Variant {

        @NotBlank(message = "Variant label is required")
        @Size(max = 100, message = "Variant label must not exceed 100 characters")
        private String label;

        // Optional: when blank the service generates a unique SKU from the variant name.
        @Size(max = 50, message = "Variant SKU must not exceed 50 characters")
        private String sku;
    }
}
