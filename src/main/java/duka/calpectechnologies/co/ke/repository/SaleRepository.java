package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {
    
    @Query("SELECT s FROM Sale s WHERE s.id = :id AND s.tenantId = :tenantId")
    Optional<Sale> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);
    
    @Query("SELECT s FROM Sale s WHERE s.tenantId = :tenantId ORDER BY s.createdAt DESC")
    List<Sale> findAllByTenantIdOrderByCreatedAtDesc(@Param("tenantId") Long tenantId);
    
    @Query("SELECT s FROM Sale s WHERE s.tenantId = :tenantId " +
           "AND (:status IS NULL OR s.status = :status) " +
           "AND (:search IS NULL " +
           "  OR LOWER(s.referenceNumber) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(s.customerName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(s.paymentMethod) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Sale> searchSales(@Param("tenantId") Long tenantId,
                           @Param("status") Sale.SaleStatus status,
                           @Param("search") String search,
                           Pageable pageable);
    
    @Query("SELECT s FROM Sale s WHERE s.tenantId = :tenantId AND s.createdAt >= :startDate AND s.createdAt <= :endDate ORDER BY s.createdAt DESC")
    List<Sale> findByTenantIdAndDateRange(
            @Param("tenantId") Long tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT s FROM Sale s WHERE s.referenceNumber = :refNumber AND s.tenantId = :tenantId")
    Optional<Sale> findByReferenceNumberAndTenantId(
            @Param("refNumber") String referenceNumber,
            @Param("tenantId") Long tenantId);
    
    @Query("SELECT SUM(s.total) FROM Sale s WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' AND s.createdAt >= :startDate AND s.createdAt <= :endDate")
    BigDecimal sumTotalByTenantIdAndDateRange(
            @Param("tenantId") Long tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT COUNT(s) FROM Sale s WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' AND s.createdAt >= :startDate AND s.createdAt <= :endDate")
    Long countByTenantIdAndDateRange(
            @Param("tenantId") Long tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT s FROM Sale s WHERE s.userId = :userId AND s.tenantId = :tenantId ORDER BY s.createdAt DESC")
    List<Sale> findByUserIdAndTenantId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);
    
    // Additional methods for dashboard
    @Query("SELECT SUM(s.total) FROM Sale s WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' AND s.createdAt >= :start AND s.createdAt <= :end")
    BigDecimal getSalesTotalByTenantIdAndDateRange(@Param("tenantId") Long tenantId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT COUNT(s) FROM Sale s WHERE s.tenantId = :tenantId AND s.createdAt >= :start AND s.createdAt <= :end")
    Long countByTenantIdAndSaleTimeBetween(@Param("tenantId") Long tenantId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT s FROM Sale s WHERE s.tenantId = :tenantId ORDER BY s.createdAt DESC")
    List<Sale> findByTenantIdOrderBySaleTimeDesc(@Param("tenantId") Long tenantId, Pageable pageable);
    
    @Query("SELECT li.productId, li.productName, SUM(li.quantity), SUM(li.lineTotal) " +
           "FROM Sale s JOIN s.lineItems li " +
           "WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' AND s.createdAt >= :since " +
           "GROUP BY li.productId, li.productName " +
           "ORDER BY SUM(li.quantity) DESC")
    List<Object[]> findTopSellingProducts(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since, Pageable pageable);

    /** Platform-wide units sold per product, used by the public shop directory. */
    @Query("SELECT li.productId, SUM(li.quantity) " +
           "FROM SaleLineItem li " +
           "WHERE li.sale.status = 'COMPLETED' AND li.sale.createdAt >= :since " +
           "GROUP BY li.productId " +
           "ORDER BY SUM(li.quantity) DESC")
    List<Object[]> findTopSellingProductsGlobal(@Param("since") LocalDateTime since, Pageable pageable);

    // ---- Reports ----

    @Query("SELECT FUNCTION('DATE', s.createdAt), SUM(s.total), COUNT(s) " +
           "FROM Sale s WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt <= :end " +
           "GROUP BY FUNCTION('DATE', s.createdAt) ORDER BY FUNCTION('DATE', s.createdAt)")
    List<Object[]> sumDailySales(@Param("tenantId") Long tenantId,
                                 @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end);

    @Query("SELECT FUNCTION('DATE', li.sale.createdAt), SUM(li.quantity) " +
           "FROM SaleLineItem li WHERE li.sale.tenantId = :tenantId AND li.sale.status = 'COMPLETED' " +
           "AND li.sale.createdAt >= :start AND li.sale.createdAt <= :end " +
           "GROUP BY FUNCTION('DATE', li.sale.createdAt)")
    List<Object[]> sumDailyUnits(@Param("tenantId") Long tenantId,
                                 @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(li.quantity), 0) FROM SaleLineItem li " +
           "WHERE li.sale.tenantId = :tenantId AND li.sale.status = 'COMPLETED' " +
           "AND li.sale.createdAt >= :start AND li.sale.createdAt <= :end")
    Long sumUnitsInRange(@Param("tenantId") Long tenantId,
                         @Param("start") LocalDateTime start,
                         @Param("end") LocalDateTime end);

    @Query("SELECT li.productId, li.productName, SUM(li.quantity), SUM(li.lineTotal) " +
           "FROM SaleLineItem li WHERE li.sale.tenantId = :tenantId AND li.sale.status = 'COMPLETED' " +
           "AND li.sale.createdAt >= :start AND li.sale.createdAt <= :end " +
           "GROUP BY li.productId, li.productName ORDER BY SUM(li.lineTotal) DESC")
    List<Object[]> productStatsInRange(@Param("tenantId") Long tenantId,
                                       @Param("start") LocalDateTime start,
                                       @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(s.platformCommission), 0) FROM Sale s " +
           "WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt < :end")
    BigDecimal sumPlatformCommission(@Param("tenantId") Long tenantId,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);

    @Query("SELECT s.tenantId, COUNT(s), SUM(s.total), COALESCE(SUM(s.platformCommission), 0), MAX(s.createdAt) " +
           "FROM Sale s WHERE s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt < :end " +
           "GROUP BY s.tenantId")
    List<Object[]> tenantTotalsInRange(@Param("start") LocalDateTime start,
                                       @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(s) FROM Sale s WHERE s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt < :end")
    long countCompletedInRange(@Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(s.total), 0) FROM Sale s WHERE s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt < :end")
    BigDecimal sumTotalInRange(@Param("start") LocalDateTime start,
                               @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(s.platformCommission), 0) FROM Sale s WHERE s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt < :end")
    BigDecimal sumCommissionInRange(@Param("start") LocalDateTime start,
                                    @Param("end") LocalDateTime end);

    @Query("SELECT s.paymentMethod, SUM(s.total), COUNT(s) FROM Sale s " +
           "WHERE s.tenantId = :tenantId AND s.status = 'COMPLETED' " +
           "AND s.createdAt >= :start AND s.createdAt <= :end " +
           "GROUP BY s.paymentMethod ORDER BY SUM(s.total) DESC")
    List<Object[]> paymentMethodStats(@Param("tenantId") Long tenantId,
                                      @Param("start") LocalDateTime start,
                                      @Param("end") LocalDateTime end);

    // ---- Profit report ----

    @Query("SELECT li.productId, li.productName, SUM(li.quantity), SUM(li.lineTotal), " +
           "SUM(COALESCE(li.unitCost, p.costPrice) * li.quantity) " +
           "FROM SaleLineItem li JOIN Product p ON p.id = li.productId " +
           "AND p.tenantId = li.sale.tenantId " +
           "WHERE li.sale.tenantId = :tenantId AND li.sale.status = 'COMPLETED' " +
           "AND li.sale.createdAt >= :start AND li.sale.createdAt <= :end " +
           "GROUP BY li.productId, li.productName ORDER BY SUM(li.lineTotal) DESC")
    List<Object[]> productProfitInRange(@Param("tenantId") Long tenantId,
                                        @Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);

    @Query("SELECT li.productId, li.productName, SUM(li.quantity), SUM(li.lineTotal), " +
           "SUM(COALESCE(li.unitCost, p.costPrice) * li.quantity) " +
           "FROM SaleLineItem li JOIN Product p ON p.id = li.productId " +
           "AND p.tenantId = li.sale.tenantId " +
           "WHERE li.sale.tenantId = :tenantId AND li.sale.status = 'COMPLETED' " +
           "AND li.sale.createdAt >= :start AND li.sale.createdAt <= :end " +
           "AND li.productId IN :productIds " +
           "GROUP BY li.productId, li.productName ORDER BY SUM(li.lineTotal) DESC")
    List<Object[]> productProfitInRangeForProducts(@Param("tenantId") Long tenantId,
                                                   @Param("productIds") List<Long> productIds,
                                                   @Param("start") LocalDateTime start,
                                                   @Param("end") LocalDateTime end);
}
