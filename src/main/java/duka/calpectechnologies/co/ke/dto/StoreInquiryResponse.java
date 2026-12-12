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
public class StoreInquiryResponse {
    private Long id;
    private String referenceNumber;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String instructions;
    private String status;
    private int itemCount;
    private BigDecimal estimatedTotal;
    private LocalDateTime createdAt;
    private LocalDateTime readAt;
    private List<StoreInquiryItemResponse> items;
}
