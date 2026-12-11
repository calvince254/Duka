package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    List<StockReservation> findByTenantIdAndCartRef(Long tenantId, String cartRef);

    @Query("SELECT COALESCE(SUM(r.quantity), 0) FROM StockReservation r " +
           "WHERE r.tenantId = :tenantId AND r.productId = :productId " +
           "AND r.expiresAt > :now AND r.cartRef <> :cartRef")
    long sumActiveExcludingCart(@Param("tenantId") Long tenantId,
                                @Param("productId") Long productId,
                                @Param("cartRef") String cartRef,
                                @Param("now") LocalDateTime now);

    @Query("SELECT COALESCE(SUM(r.quantity), 0) FROM StockReservation r " +
           "WHERE r.tenantId = :tenantId AND r.productId = :productId " +
           "AND r.expiresAt > :now")
    long sumActiveForProduct(@Param("tenantId") Long tenantId,
                             @Param("productId") Long productId,
                             @Param("now") LocalDateTime now);

    long deleteByExpiresAtBefore(LocalDateTime now);
}
