package duka.calpectechnologies.co.ke.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class ExpenseResponse {
    private Long id;
    private LocalDate expenseDate;
    private String category;
    private String description;
    private BigDecimal amount;
    private LocalDateTime createdAt;
}
