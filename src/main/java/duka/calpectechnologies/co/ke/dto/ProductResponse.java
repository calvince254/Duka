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
    private Integer quantity;
    private String unit;
    private Boolean stocked;
    private String qrCodeValue;
    private Integer qrLabeledQty;
    private String description;
    private Boolean active;
    private Boolean online;
    private List<ProductImageResponse> images;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
