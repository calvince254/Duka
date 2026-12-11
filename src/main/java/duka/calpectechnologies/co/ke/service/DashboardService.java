package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.DashboardStatsResponse;
import duka.calpectechnologies.co.ke.entity.PurchaseOrder;
import duka.calpectechnologies.co.ke.entity.Sale;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.PurchaseOrderRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DashboardService {
    
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    
    public DashboardService(SaleRepository saleRepository,
                            ProductRepository productRepository,
                            PurchaseOrderRepository purchaseOrderRepository,
                            TenantSettingsRepository tenantSettingsRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
    }
    
    public DashboardStatsResponse getDashboardStats() {
        Long tenantId = TenantContext.getCurrentTenant();
        DashboardStatsResponse stats = new DashboardStatsResponse();
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime startOfWeek = LocalDate.now().minusDays(7).atStartOfDay();
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        
        // Sales statistics
        stats.setTodaySales(getSalesTotal(tenantId, startOfDay, now));
        stats.setWeekSales(getSalesTotal(tenantId, startOfWeek, now));
        stats.setMonthSales(getSalesTotal(tenantId, startOfMonth, now));
        
        stats.setTodayTransactions(getSalesCount(tenantId, startOfDay, now));
        stats.setWeekTransactions(getSalesCount(tenantId, startOfWeek, now));
        stats.setMonthTransactions(getSalesCount(tenantId, startOfMonth, now));
        
        // Product statistics
        int lowStockThreshold = tenantSettingsRepository.findByTenantId(tenantId)
                .map(s -> s.getLowStockThreshold())
                .orElse(10);
        
        stats.setTotalProducts((int) productRepository.countByTenantIdAndActiveTrue(tenantId));
        stats.setLowStockProducts((int) productRepository.countByTenantIdAndQuantityLessThanAndActiveTrue(tenantId, lowStockThreshold));
        stats.setOutOfStockProducts((int) productRepository.countByTenantIdAndQuantityAndActiveTrue(tenantId, 0));
        
        // Pending orders
        stats.setPendingOrders((int) purchaseOrderRepository.countByTenantIdAndStatus(tenantId, PurchaseOrder.PurchaseOrderStatus.PENDING));
        
        // Top selling products (last 30 days)
        stats.setTopSellingProducts(getTopSellingProducts(tenantId, 5));
        
        // Recent sales
        stats.setRecentSales(getRecentSales(tenantId, 5));
        
        // Sales trend (last 7 days)
        stats.setSalesTrend(getSalesTrend(tenantId, 7));
        
        return stats;
    }
    
    private BigDecimal getSalesTotal(Long tenantId, LocalDateTime start, LocalDateTime end) {
        BigDecimal total = saleRepository.getSalesTotalByTenantIdAndDateRange(tenantId, start, end);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    private int getSalesCount(Long tenantId, LocalDateTime start, LocalDateTime end) {
        Long count = saleRepository.countByTenantIdAndSaleTimeBetween(tenantId, start, end);
        return count != null ? count.intValue() : 0;
    }
    
    private List<DashboardStatsResponse.TopSellingProduct> getTopSellingProducts(Long tenantId, int limit) {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<Object[]> results = saleRepository.findTopSellingProducts(tenantId, thirtyDaysAgo, PageRequest.of(0, limit));
        
        return results.stream()
                .map(row -> {
                    DashboardStatsResponse.TopSellingProduct product = new DashboardStatsResponse.TopSellingProduct();
                    product.setProductId((Long) row[0]);
                    product.setProductName((String) row[1]);
                    product.setQuantitySold(((Number) row[2]).intValue());
                    product.setRevenue((BigDecimal) row[3]);
                    return product;
                })
                .collect(Collectors.toList());
    }
    
    private List<DashboardStatsResponse.RecentSale> getRecentSales(Long tenantId, int limit) {
        return saleRepository.findByTenantIdOrderBySaleTimeDesc(tenantId, PageRequest.of(0, limit))
                .stream()
                .map(sale -> {
                    DashboardStatsResponse.RecentSale recentSale = new DashboardStatsResponse.RecentSale();
                    recentSale.setSaleId(sale.getId());
                    recentSale.setReceiptNumber(sale.getReceiptNumber());
                    recentSale.setTotalAmount(sale.getTotalAmount());
                    recentSale.setCustomerName(sale.getCustomerName());
                    recentSale.setSaleTime(sale.getSaleTime());
                    return recentSale;
                })
                .collect(Collectors.toList());
    }
    
    private List<DashboardStatsResponse.SalesTrendItem> getSalesTrend(Long tenantId, int days) {
        List<DashboardStatsResponse.SalesTrendItem> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        
        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.atTime(LocalTime.MAX);
            
            DashboardStatsResponse.SalesTrendItem item = new DashboardStatsResponse.SalesTrendItem();
            item.setDate(date.toString());
            item.setAmount(getSalesTotal(tenantId, start, end));
            item.setTransactions(getSalesCount(tenantId, start, end));
            trend.add(item);
        }
        
        return trend;
    }
}
