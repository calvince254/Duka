package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.StockLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface StockLotRepository extends JpaRepository<StockLot, Long> {

    @Query("select coalesce(sum(l.quantityRemaining), 0) from StockLot l " +
           "where l.tenantId = :tenantId and l.productId = :productId and l.quantityRemaining > 0")
    long sumRemaining(@Param("tenantId") Long tenantId, @Param("productId") Long productId);

    @Query("select coalesce(sum(l.quantityRemaining), 0) from StockLot l " +
           "where l.tenantId = :tenantId and l.productId = :productId " +
           "and l.sellingPrice = :sellingPrice and l.quantityRemaining > 0")
    long sumRemainingAtPrice(@Param("tenantId") Long tenantId, @Param("productId") Long productId,
                             @Param("sellingPrice") BigDecimal sellingPrice);

    @Query("select count(l) from StockLot l " +
           "where l.tenantId = :tenantId and l.productId = :productId " +
           "and l.sellingPrice = :sellingPrice")
    long countAtPrice(@Param("tenantId") Long tenantId, @Param("productId") Long productId,
                      @Param("sellingPrice") BigDecimal sellingPrice);

    List<StockLot> findByTenantIdAndProductIdAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
            Long tenantId, Long productId, Integer remaining);

    List<StockLot> findByTenantIdAndProductIdInAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
            Long tenantId, List<Long> productIds, Integer remaining);

    @Modifying
    @Query("update StockLot l set l.sellingPrice = :price " +
           "where l.tenantId = :tenantId and l.productId = :productId and l.quantityRemaining > 0")
    int repriceOpenLots(@Param("tenantId") Long tenantId,
                        @Param("productId") Long productId,
                        @Param("price") BigDecimal price);
}
