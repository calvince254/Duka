package duka.calpectechnologies.co.ke.dto;

import java.math.BigDecimal;
import java.util.List;

public class DashboardStatsResponse {
    
    private BigDecimal todaySales;
    private BigDecimal weekSales;
    private BigDecimal monthSales;
    private int todayTransactions;
    private int weekTransactions;
    private int monthTransactions;
    private int totalProducts;
    private int lowStockProducts;
    private int outOfStockProducts;
    private int pendingOrders;
    private List<TopSellingProduct> topSellingProducts;
    private List<RecentSale> recentSales;
    private List<SalesTrendItem> salesTrend;
    
    // Getters and Setters
    public BigDecimal getTodaySales() {
        return todaySales;
    }
    
    public void setTodaySales(BigDecimal todaySales) {
        this.todaySales = todaySales;
    }
    
    public BigDecimal getWeekSales() {
        return weekSales;
    }
    
    public void setWeekSales(BigDecimal weekSales) {
        this.weekSales = weekSales;
    }
    
    public BigDecimal getMonthSales() {
        return monthSales;
    }
    
    public void setMonthSales(BigDecimal monthSales) {
        this.monthSales = monthSales;
    }
    
    public int getTodayTransactions() {
        return todayTransactions;
    }
    
    public void setTodayTransactions(int todayTransactions) {
        this.todayTransactions = todayTransactions;
    }
    
    public int getWeekTransactions() {
        return weekTransactions;
    }
    
    public void setWeekTransactions(int weekTransactions) {
        this.weekTransactions = weekTransactions;
    }
    
    public int getMonthTransactions() {
        return monthTransactions;
    }
    
    public void setMonthTransactions(int monthTransactions) {
        this.monthTransactions = monthTransactions;
    }
    
    public int getTotalProducts() {
        return totalProducts;
    }
    
    public void setTotalProducts(int totalProducts) {
        this.totalProducts = totalProducts;
    }
    
    public int getLowStockProducts() {
        return lowStockProducts;
    }
    
    public void setLowStockProducts(int lowStockProducts) {
        this.lowStockProducts = lowStockProducts;
    }
    
    public int getOutOfStockProducts() {
        return outOfStockProducts;
    }
    
    public void setOutOfStockProducts(int outOfStockProducts) {
        this.outOfStockProducts = outOfStockProducts;
    }
    
    public int getPendingOrders() {
        return pendingOrders;
    }
    
    public void setPendingOrders(int pendingOrders) {
        this.pendingOrders = pendingOrders;
    }
    
    public List<TopSellingProduct> getTopSellingProducts() {
        return topSellingProducts;
    }
    
    public void setTopSellingProducts(List<TopSellingProduct> topSellingProducts) {
        this.topSellingProducts = topSellingProducts;
    }
    
    public List<RecentSale> getRecentSales() {
        return recentSales;
    }
    
    public void setRecentSales(List<RecentSale> recentSales) {
        this.recentSales = recentSales;
    }
    
    public List<SalesTrendItem> getSalesTrend() {
        return salesTrend;
    }
    
    public void setSalesTrend(List<SalesTrendItem> salesTrend) {
        this.salesTrend = salesTrend;
    }
    
    public static class TopSellingProduct {
        
        private Long productId;
        private String productName;
        private int quantitySold;
        private BigDecimal revenue;
        
        public Long getProductId() {
            return productId;
        }
        
        public void setProductId(Long productId) {
            this.productId = productId;
        }
        
        public String getProductName() {
            return productName;
        }
        
        public void setProductName(String productName) {
            this.productName = productName;
        }
        
        public int getQuantitySold() {
            return quantitySold;
        }
        
        public void setQuantitySold(int quantitySold) {
            this.quantitySold = quantitySold;
        }
        
        public BigDecimal getRevenue() {
            return revenue;
        }
        
        public void setRevenue(BigDecimal revenue) {
            this.revenue = revenue;
        }
    }
    
    public static class RecentSale {
        
        private Long saleId;
        private String receiptNumber;
        private BigDecimal totalAmount;
        private String customerName;
        private java.time.LocalDateTime saleTime;
        
        public Long getSaleId() {
            return saleId;
        }
        
        public void setSaleId(Long saleId) {
            this.saleId = saleId;
        }
        
        public String getReceiptNumber() {
            return receiptNumber;
        }
        
        public void setReceiptNumber(String receiptNumber) {
            this.receiptNumber = receiptNumber;
        }
        
        public BigDecimal getTotalAmount() {
            return totalAmount;
        }
        
        public void setTotalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
        }
        
        public String getCustomerName() {
            return customerName;
        }
        
        public void setCustomerName(String customerName) {
            this.customerName = customerName;
        }
        
        public java.time.LocalDateTime getSaleTime() {
            return saleTime;
        }
        
        public void setSaleTime(java.time.LocalDateTime saleTime) {
            this.saleTime = saleTime;
        }
    }
    
    public static class SalesTrendItem {
        
        private String date;
        private BigDecimal amount;
        private int transactions;
        
        public String getDate() {
            return date;
        }
        
        public void setDate(String date) {
            this.date = date;
        }
        
        public BigDecimal getAmount() {
            return amount;
        }
        
        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }
        
        public int getTransactions() {
            return transactions;
        }
        
        public void setTransactions(int transactions) {
            this.transactions = transactions;
        }
    }
}
