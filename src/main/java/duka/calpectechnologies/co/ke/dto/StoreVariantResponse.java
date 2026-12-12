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
public class StoreVariantResponse {

    private Long id;
    private String label;
    private BigDecimal price;
    private Integer quantity;
    private boolean inStock;
    private List<ProductImageResponse> images;
}
