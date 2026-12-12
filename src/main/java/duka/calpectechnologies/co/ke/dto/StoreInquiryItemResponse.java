package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreInquiryItemResponse {
    private Long productId;
    private String productName;
    private String variantLabel;
    private BigDecimal unitPrice;
    private int quantity;
    private BigDecimal lineTotal;
}
