package duka.calpectechnologies.co.ke.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class ProfitReportResponse {

    private LocalDate rangeStart;
    private LocalDate rangeEnd;

    /** Empty means no product filter: totals cover every product in the range. */
    private List<Long> productIds;

    /** Totals for the selected products (all products when no filter). */
    private Summary summary;
    /** Totals for every product sold in the range; expenses are subtracted from these. */
    private Summary rangeTotals;

    private List<ProductProfit> products;
    private List<ExpenseResponse> expenses;
    private BigDecimal expenseTotal;
    private BigDecimal netProfit;

    @Data
    @Builder
    public static class Summary {
        private long quantity;
        private BigDecimal revenue;
        private BigDecimal cost;
        private BigDecimal profit;
    }

    @Data
    @Builder
    public static class ProductProfit {
        private Long productId;
        private String productName;
        private long quantity;
        private BigDecimal revenue;
        private BigDecimal cost;
        private BigDecimal profit;
    }

    @Data
    @Builder
    public static class ProductOption {
        private Long productId;
        private String productName;
    }
}
