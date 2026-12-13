package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class SaleRequest {

    @NotEmpty(message = "At least one line item is required")
    @Valid
    private List<SaleLineItemRequest> lineItems;

    @NotNull(message = "Payment method is required")
    private String paymentMethod;

    private String notes;

    // Absolute discount in KES applied to the VAT-inclusive gross total
    private BigDecimal discount;
    
    private String deviceId;
    
    // Customer information for receipts
    private String customerName;
    
    private String customerEmail;
    
    // For offline sync, client can provide the reference number
    private String referenceNumber;
    
    // Timestamp from the device (for offline sales)
    private Long clientTimestamp;

    // Local sale time reported by an offline client; otherwise derived from clientTimestamp.
    private LocalDateTime saleTime;

    // Open cart that held stock reservations for this sale
    private String cartRef;
}
