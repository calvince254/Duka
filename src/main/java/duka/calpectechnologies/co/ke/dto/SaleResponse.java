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
public class SaleResponse {

    private Long id;
    private String referenceNumber;
    private String receiptNumber;
    private Long userId;
    private String userName;
    private String customerName;
    private String customerEmail;
    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal discount;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private String status;
    private String notes;
    private List<SaleLineItemResponse> lineItems;
    private LocalDateTime saleTime;
    private LocalDateTime createdAt;
}
