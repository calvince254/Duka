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
public class StoreInquiryCreatedResponse {
    private String referenceNumber;
    private int itemCount;
    private BigDecimal estimatedTotal;
    private LocalDateTime createdAt;
}
