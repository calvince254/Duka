package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ReportResponse;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final String[] DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final int MAX_DAYS = 366;

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final TenantSettingsRepository tenantSettingsRepository;

    public ReportService(SaleRepository saleRepository,
                         ProductRepository productRepository,
                         TenantSettingsRepository tenantSettingsRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
    }

    public ReportResponse getReport(LocalDate from, LocalDate to) {
        Long tenantId = TenantContext.getCurrentTenant();
        LocalDate today = LocalDate.now();
        LocalDate end = to != null ? to : today;
        LocalDate start = from != null ? from : end.minusDays(6);
        if (start.isAfter(end)) {
            LocalDate swap = start;
            start = end;
            end = swap;
        }
        if (start.isBefore(end.minusDays(MAX_DAYS - 1L))) {
            start = end.minusDays(MAX_DAYS - 1L);
        }
        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;
        int days = (int) ChronoUnit.DAYS.between(rangeStart, rangeEnd) + 1;

        Map<LocalDate, DailyAgg> current = loadDaily(tenantId, rangeStart, rangeEnd);
        LocalDate prevEnd = rangeStart.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(days - 1L);
        Map<LocalDate, DailyAgg> previous = loadDaily(tenantId, prevStart, prevEnd);

        List<ReportResponse.DailyPoint> daily = new ArrayList<>(days);
        List<ReportResponse.DailyPoint> previousDaily = new ArrayList<>(days);
        BigDecimal revenue = ZERO;
        long transactions = 0;
        long units = 0;
        int daysWithSales = 0;
        String bestDay = null;
        BigDecimal bestDayRevenue = ZERO;

        for (int i = 0; i < days; i++) {
            LocalDate date = rangeStart.plusDays(i);
            DailyAgg agg = current.getOrDefault(date, new DailyAgg());
            daily.add(ReportResponse.DailyPoint.builder()
                    .date(date.toString())
                    .revenue(agg.revenue)
                    .transactions(agg.transactions)
                    .units(agg.units)
                    .build());
            revenue = revenue.add(agg.revenue);
            transactions += agg.transactions;
            units += agg.units;
            if (agg.transactions > 0) {
                daysWithSales++;
            }
            if (agg.revenue.compareTo(bestDayRevenue) > 0) {
                bestDayRevenue = agg.revenue;
                bestDay = date.toString();
            }

            LocalDate prevDate = prevStart.plusDays(i);
            DailyAgg prevAgg = previous.getOrDefault(prevDate, new DailyAgg());
            previousDaily.add(ReportResponse.DailyPoint.builder()
                    .date(prevDate.toString())
                    .revenue(prevAgg.revenue)
                    .transactions(prevAgg.transactions)
                    .units(prevAgg.units)
                    .build());
        }

        BigDecimal previousRevenue = ZERO;
        long previousTransactions = 0;
        for (ReportResponse.DailyPoint point : previousDaily) {
            previousRevenue = previousRevenue.add(point.getRevenue());
            previousTransactions += point.getTransactions();
        }
        Long prevUnitsRaw = saleRepository.sumUnitsInRange(tenantId, prevStart.atStartOfDay(), prevEnd.atTime(LocalTime.MAX));
        long previousUnits = prevUnitsRaw != null ? prevUnitsRaw : 0;

        ReportResponse.Summary summary = ReportResponse.Summary.builder()
                .revenue(revenue)
                .previousRevenue(previousRevenue)
                .transactions(transactions)
                .previousTransactions(previousTransactions)
                .units(units)
                .previousUnits(previousUnits)
                .avgSale(avgSale(revenue, transactions))
                .previousAvgSale(avgSale(previousRevenue, previousTransactions))
                .build();

        List<ReportResponse.ProductStat> products = loadProducts(tenantId, rangeStart, rangeEnd, revenue);
        List<ReportResponse.PaymentStat> payments = loadPayments(tenantId, rangeStart, rangeEnd, revenue);
        InventoryReport inventoryReport = buildInventory(tenantId, products);

        return ReportResponse.builder()
                .from(rangeStart.toString())
                .to(rangeEnd.toString())
                .days(days)
                .summary(summary)
                .daily(daily)
                .previousDaily(previousDaily)
                .bestDay(bestDay)
                .bestDayRevenue(bestDayRevenue)
                .itemsPerSale(transactions > 0 ? round((double) units / transactions, 2) : 0)
                .products(products)
                .payments(payments)
                .busiestDays(busiestDays(daily))
                .catalog(inventoryReport.catalog)
                .inventory(inventoryReport.inventory)
                .build();
    }

    private Map<LocalDate, DailyAgg> loadDaily(Long tenantId, LocalDate from, LocalDate to) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atTime(LocalTime.MAX);
        Map<LocalDate, DailyAgg> map = new HashMap<>();
        for (Object[] row : saleRepository.sumDailySales(tenantId, start, end)) {
            DailyAgg agg = map.computeIfAbsent(toLocalDate(row[0]), key -> new DailyAgg());
            agg.revenue = row[1] != null ? (BigDecimal) row[1] : ZERO;
            agg.transactions = ((Number) row[2]).longValue();
        }
        for (Object[] row : saleRepository.sumDailyUnits(tenantId, start, end)) {
            DailyAgg agg = map.computeIfAbsent(toLocalDate(row[0]), key -> new DailyAgg());
            agg.units = ((Number) row[1]).longValue();
        }
        return map;
    }

    private List<ReportResponse.ProductStat> loadProducts(Long tenantId, LocalDate from, LocalDate to, BigDecimal total) {
        List<ReportResponse.ProductStat> products = new ArrayList<>();
        for (Object[] row : saleRepository.productStatsInRange(tenantId, from.atStartOfDay(), to.atTime(LocalTime.MAX))) {
            BigDecimal lineRevenue = row[3] != null ? (BigDecimal) row[3] : ZERO;
            products.add(ReportResponse.ProductStat.builder()
                    .productId((Long) row[0])
                    .name((String) row[1])
                    .quantity(((Number) row[2]).longValue())
                    .revenue(lineRevenue)
                    .share(total.compareTo(ZERO) > 0
                            ? lineRevenue.multiply(BigDecimal.valueOf(100))
                                .divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0)
                    .build());
        }
        return products;
    }

    private List<ReportResponse.PaymentStat> loadPayments(Long tenantId, LocalDate from, LocalDate to, BigDecimal total) {
        List<ReportResponse.PaymentStat> payments = new ArrayList<>();
        for (Object[] row : saleRepository.paymentMethodStats(tenantId, from.atStartOfDay(), to.atTime(LocalTime.MAX))) {
            BigDecimal amount = row[1] != null ? (BigDecimal) row[1] : ZERO;
            payments.add(ReportResponse.PaymentStat.builder()
                    .method(row[0] != null ? (String) row[0] : "OTHER")
                    .amount(amount)
                    .count(((Number) row[2]).longValue())
                    .share(total.compareTo(ZERO) > 0
                            ? amount.multiply(BigDecimal.valueOf(100))
                                .divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0)
                    .build());
        }
        return payments;
    }

    private List<ReportResponse.BusiestDay> busiestDays(List<ReportResponse.DailyPoint> daily) {
        BigDecimal[] totals = new BigDecimal[7];
        for (int i = 0; i < 7; i++) {
            totals[i] = ZERO;
        }
        for (ReportResponse.DailyPoint point : daily) {
            int index = LocalDate.parse(point.getDate()).getDayOfWeek().getValue() % 7;
            totals[index] = totals[index].add(point.getRevenue());
        }
        List<ReportResponse.BusiestDay> days = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            days.add(ReportResponse.BusiestDay.builder().day(DAY_NAMES[i]).revenue(totals[i]).build());
        }
        return days;
    }

    private InventoryReport buildInventory(Long tenantId, List<ReportResponse.ProductStat> productStats) {
        int threshold = tenantSettingsRepository.findByTenantId(tenantId)
                .map(settings -> settings.getLowStockThreshold())
                .orElse(10);

        Map<Long, Long> soldByProduct = new HashMap<>();
        for (ReportResponse.ProductStat stat : productStats) {
            soldByProduct.put(stat.getProductId(), stat.getQuantity());
        }

        // One row per product family; a plain product is a family of one.
        Map<String, InventoryGroup> groups = new HashMap<>();
        for (Product product : productRepository.findAllByTenantIdAndActiveTrue(tenantId)) {
            String groupName = trimToNull(product.getGroupName());
            String key = groupName != null ? "g:" + groupName : "p:" + product.getId();
            InventoryGroup group = groups.computeIfAbsent(key, ignored -> new InventoryGroup(
                    groupName != null ? groupName : product.getName(),
                    groupName != null ? null : product.getSku(),
                    product.getId()));

            int quantity = product.getQuantity() != null ? product.getQuantity() : 0;
            BigDecimal price = product.getPrice() != null ? product.getPrice() : ZERO;
            group.variantCount++;
            group.stock += quantity;
            group.stockValue = group.stockValue.add(price.multiply(BigDecimal.valueOf(quantity)));
            group.soldInRange += soldByProduct.getOrDefault(product.getId(), 0L);
            group.stocked = group.stocked || Boolean.TRUE.equals(product.getStocked());
        }

        // Products tab: every active family, restocked or not.
        List<ReportResponse.CatalogItem> catalog = new ArrayList<>();
        for (InventoryGroup group : groups.values()) {
            catalog.add(ReportResponse.CatalogItem.builder()
                    .productId(group.productId)
                    .name(group.name)
                    .sku(group.sku)
                    .variantCount(group.variantCount)
                    .stocked(group.stocked)
                    .stock(group.stock)
                    .soldInRange(group.soldInRange)
                    .build());
        }
        catalog.sort(Comparator.comparing(ReportResponse.CatalogItem::getName, String.CASE_INSENSITIVE_ORDER));

        // Inventory tab: only families that have been restocked at least once.
        BigDecimal stockValue = ZERO;
        int lowStock = 0;
        int outOfStock = 0;
        List<ReportResponse.InventoryItem> items = new ArrayList<>();
        for (InventoryGroup group : groups.values()) {
            if (!group.stocked) {
                continue;
            }
            stockValue = stockValue.add(group.stockValue);
            String status;
            if (group.stock == 0) {
                status = "OUT";
                outOfStock++;
            } else if (group.stock < threshold) {
                status = "LOW";
                lowStock++;
            } else {
                status = "IN_STOCK";
            }
            items.add(ReportResponse.InventoryItem.builder()
                    .productId(group.productId)
                    .name(group.name)
                    .sku(group.sku)
                    .variantCount(group.variantCount)
                    .stock(group.stock)
                    .status(status)
                    .soldInRange(group.soldInRange)
                    .build());
        }
        items.sort(Comparator
                .comparingInt((ReportResponse.InventoryItem item) -> switch (item.getStatus()) {
                    case "OUT" -> 0;
                    case "LOW" -> 1;
                    default -> 2;
                })
                .thenComparingInt(ReportResponse.InventoryItem::getStock)
                .thenComparing(ReportResponse.InventoryItem::getName, String.CASE_INSENSITIVE_ORDER));

        ReportResponse.Inventory inventory = ReportResponse.Inventory.builder()
                .totalProducts(items.size())
                .lowStock(lowStock)
                .outOfStock(outOfStock)
                .stockValue(stockValue)
                .lowStockThreshold(threshold)
                .items(items)
                .build();
        return new InventoryReport(inventory, catalog);
    }

    private BigDecimal avgSale(BigDecimal revenue, long transactions) {
        return transactions > 0
                ? revenue.divide(BigDecimal.valueOf(transactions), 2, RoundingMode.HALF_UP)
                : ZERO;
    }

    private double round(double value, int places) {
        BigDecimal factor = BigDecimal.valueOf(Math.pow(10, places));
        return BigDecimal.valueOf(value).multiply(factor).setScale(0, RoundingMode.HALF_UP)
                .divide(factor, places, RoundingMode.HALF_UP).doubleValue();
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate();
        }
        return LocalDate.parse(value.toString().substring(0, 10));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static class DailyAgg {
        private BigDecimal revenue = ZERO;
        private long transactions;
        private long units;
    }

    private static class InventoryGroup {
        private final String name;
        private final String sku;
        private final Long productId;
        private int variantCount;
        private int stock;
        private BigDecimal stockValue = ZERO;
        private long soldInRange;
        private boolean stocked;

        private InventoryGroup(String name, String sku, Long productId) {
            this.name = name;
            this.sku = sku;
            this.productId = productId;
        }
    }

    private static class InventoryReport {
        private final ReportResponse.Inventory inventory;
        private final List<ReportResponse.CatalogItem> catalog;

        private InventoryReport(ReportResponse.Inventory inventory, List<ReportResponse.CatalogItem> catalog) {
            this.inventory = inventory;
            this.catalog = catalog;
        }
    }
}
