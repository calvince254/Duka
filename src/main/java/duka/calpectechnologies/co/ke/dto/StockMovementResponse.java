package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockMovementResponse {

    private Long id;
    private Long productId;
    private Integer quantity;
    private Integer previousStock;
    private Integer newStock;
    private String source;
    private String note;
    private String createdBy;
    private LocalDateTime createdAt;
}
