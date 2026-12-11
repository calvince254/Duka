package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ExpenseResponse;
import duka.calpectechnologies.co.ke.dto.ProfitReportResponse;
import duka.calpectechnologies.co.ke.entity.Expense;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.repository.ExpenseRepository;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProfitReportService {

    private static final int SEARCH_LIMIT = 20;

    private final SaleRepository saleRepository;
    private final ExpenseRepository expenseRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public ProfitReportResponse getProfitReport(String month, LocalDate from, LocalDate to,
                                                List<Long> productIds) {
        Long tenantId = TenantContext.getCurrentTenant();
        LocalDate rangeStart = resolveRangeStart(month, from, to);
        LocalDate rangeEnd = resolveRangeEnd(month, from, to);
        if (rangeStart.isAfter(rangeEnd)) {
            LocalDate swap = rangeStart;
            rangeStart = rangeEnd;
            rangeEnd = swap;
        }

        List<Long> selected = productIds == null ? List.of() : productIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        List<ProfitReportResponse.ProductProfit> products = loadProductProfit(
                tenantId, selected, rangeStart, rangeEnd);
        ProfitReportResponse.Summary summary = summarize(products);

        ProfitReportResponse.Summary rangeTotals = summary;
        if (!selected.isEmpty()) {
            rangeTotals = summarize(loadProductProfit(tenantId, List.of(), rangeStart, rangeEnd));
        }

        List<Expense> rangeExpenses = expenseRepository.findByTenantIdAndDateRange(tenantId, rangeStart, rangeEnd);
        List<ExpenseResponse> expenses = rangeExpenses.stream()
                .map(this::toExpenseResponse)
                .toList();
        BigDecimal expenseTotal = rangeExpenses.stream()
                .map(Expense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal netProfit = rangeTotals.getProfit().subtract(expenseTotal)
                .setScale(2, RoundingMode.HALF_UP);

        return ProfitReportResponse.builder()
                .rangeStart(rangeStart)
                .rangeEnd(rangeEnd)
                .productIds(selected)
                .summary(summary)
                .rangeTotals(rangeTotals)
                .products(products)
                .expenses(expenses)
                .expenseTotal(expenseTotal)
                .netProfit(netProfit)
                .build();
    }

    @Transactional(readOnly = true)
    public List<ProfitReportResponse.ProductOption> searchProducts(String query) {
        Long tenantId = TenantContext.getCurrentTenant();
        List<Product> matches = query == null || query.isBlank()
                ? productRepository.findAllByTenantIdAndActiveTrue(tenantId)
                : productRepository.searchByName(tenantId, query.trim());
        return matches.stream()
                .sorted(Comparator.comparing(Product::getName, String.CASE_INSENSITIVE_ORDER))
                .limit(SEARCH_LIMIT)
                .map(product -> ProfitReportResponse.ProductOption.builder()
                        .productId(product.getId())
                        .productName(product.getName())
                        .build())
                .toList();
    }

    private List<ProfitReportResponse.ProductProfit> loadProductProfit(Long tenantId, List<Long> productIds,
                                                                      LocalDate rangeStart, LocalDate rangeEnd) {
        List<Object[]> rows = productIds.isEmpty()
                ? saleRepository.productProfitInRange(
                        tenantId, rangeStart.atStartOfDay(), rangeEnd.atTime(LocalTime.MAX))
                : saleRepository.productProfitInRangeForProducts(
                        tenantId, productIds, rangeStart.atStartOfDay(), rangeEnd.atTime(LocalTime.MAX));

        return rows.stream()
                .map(row -> {
                    BigDecimal revenue = toMoney(row[3]);
                    BigDecimal cost = toMoney(row[4]);
                    return ProfitReportResponse.ProductProfit.builder()
                            .productId(((Number) row[0]).longValue())
                            .productName((String) row[1])
                            .quantity(((Number) row[2]).longValue())
                            .revenue(revenue)
                            .cost(cost)
                            .profit(revenue.subtract(cost).setScale(2, RoundingMode.HALF_UP))
                            .build();
                })
                .toList();
    }

    private ProfitReportResponse.Summary summarize(List<ProfitReportResponse.ProductProfit> products) {
        long quantity = 0;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
        for (ProfitReportResponse.ProductProfit product : products) {
            quantity += product.getQuantity();
            revenue = revenue.add(product.getRevenue());
            cost = cost.add(product.getCost());
        }
        return ProfitReportResponse.Summary.builder()
                .quantity(quantity)
                .revenue(revenue.setScale(2, RoundingMode.HALF_UP))
                .cost(cost.setScale(2, RoundingMode.HALF_UP))
                .profit(revenue.subtract(cost).setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    private BigDecimal toMoney(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP);
    }

    private ExpenseResponse toExpenseResponse(Expense expense) {
        return ExpenseResponse.builder()
                .id(expense.getId())
                .expenseDate(expense.getExpenseDate())
                .category(expense.getCategory())
                .description(expense.getDescription())
                .amount(expense.getAmount())
                .createdAt(expense.getCreatedAt())
                .build();
    }

    private LocalDate resolveRangeStart(String month, LocalDate from, LocalDate to) {
        if (from != null) {
            return from;
        }
        if (to != null) {
            return to;
        }
        return parseMonth(month).atDay(1);
    }

    private LocalDate resolveRangeEnd(String month, LocalDate from, LocalDate to) {
        if (to != null) {
            return to;
        }
        if (from != null) {
            return from;
        }
        return parseMonth(month).atEndOfMonth();
    }

    private YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (RuntimeException ex) {
            return YearMonth.now();
        }
    }
}
