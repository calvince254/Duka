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
public class StoreInquirySummaryResponse {
    private Long id;
    private String referenceNumber;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String status;
    private int itemCount;
    private BigDecimal estimatedTotal;
    private boolean hasInstructions;
    private LocalDateTime createdAt;
    private LocalDateTime readAt;
}
