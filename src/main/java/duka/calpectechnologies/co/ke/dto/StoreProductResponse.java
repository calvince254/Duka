package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreProductResponse {

    // Representative variant; every variant in the family resolves to this same product.
    private Long id;
    private String name;
    private String category;
    private String description;
    // Cheapest priced variant; zero when no variant has been priced yet.
    private BigDecimal price;
    private boolean inStock;
    private boolean hasVariants;
    private List<StoreVariantResponse> variants;
    private List<ProductImageResponse> images;
}
