package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockLotResponse {

    private Long id;
    private Long productId;
    private Integer quantityReceived;
    private Integer quantityRemaining;
    private BigDecimal unitCost;
    private BigDecimal sellingPrice;
    private String note;
    private String supplierName;
    private String supplierPhone;
    private String receiptPath;
    private String createdBy;
    private LocalDateTime createdAt;
}
