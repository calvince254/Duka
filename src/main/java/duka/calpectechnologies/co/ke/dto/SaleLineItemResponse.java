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
public class SaleLineItemResponse {

    private Long id;
    private Long productId;
    private String productName;
    private String productQrCode;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;
    
    // Alias for lineTotal used by receipt service
    public BigDecimal getSubtotal() {
        return lineTotal;
    }
}
