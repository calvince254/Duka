package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductResponse {

    private Long id;
    private String name;
    private String sku;
    private String category;
    private String type;
    private String groupName;
    private String variantAttributes;
    private BigDecimal price;
    private BigDecimal costPrice;
    private Boolean wholesaleEnabled;
    private Integer wholesaleMinQty;
    private BigDecimal wholesalePrice;
    private Integer quantity;
    private String unit;
    private Boolean stocked;
    private String qrCodeValue;
    private Integer qrLabeledQty;
    private String description;
    private Boolean active;
    private Boolean online;
    private List<ProductImageResponse> images;
    // Every selling price this product still has stock at (older batches keep their price).
    private List<ProductPriceOption> priceOptions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
