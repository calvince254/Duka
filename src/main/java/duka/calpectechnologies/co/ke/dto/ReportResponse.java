package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportResponse {

    private String from;
    private String to;
    private int days;

    private Summary summary;
    private List<DailyPoint> daily;
    private List<DailyPoint> previousDaily;
    private String bestDay;
    private BigDecimal bestDayRevenue;
    private double itemsPerSale;

    private List<ProductStat> products;
    private List<PaymentStat> payments;
    private List<BusiestDay> busiestDays;
    private List<CatalogItem> catalog;
    private Inventory inventory;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private BigDecimal revenue;
        private BigDecimal previousRevenue;
        private long transactions;
        private long previousTransactions;
        private long units;
        private long previousUnits;
        private BigDecimal avgSale;
        private BigDecimal previousAvgSale;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyPoint {
        private String date;
        private BigDecimal revenue;
        private long transactions;
        private long units;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductStat {
        private Long productId;
        private String name;
        private long quantity;
        private BigDecimal revenue;
        private double share;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentStat {
        private String method;
        private BigDecimal amount;
        private long count;
        private double share;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BusiestDay {
        private String day;
        private BigDecimal revenue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CatalogItem {
        private Long productId;
        private String name;
        private String sku;
        private int variantCount;
        private boolean stocked;
        private int stock;
        private long soldInRange;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Inventory {
        private int totalProducts;
        private int lowStock;
        private int outOfStock;
        private BigDecimal stockValue;
        private int lowStockThreshold;
        private List<InventoryItem> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InventoryItem {
        private Long productId;
        private String name;
        private String sku;
        private int variantCount;
        private int stock;
        private String status;
        private long soldInRange;
    }
}
