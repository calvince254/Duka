package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.SaleRefund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRefundRepository extends JpaRepository<SaleRefund, Long> {
    
    @Query("SELECT r FROM SaleRefund r WHERE r.originalSaleId = :saleId AND r.tenantId = :tenantId")
    List<SaleRefund> findByOriginalSaleIdAndTenantId(
            @Param("saleId") Long saleId,
            @Param("tenantId") Long tenantId);
    
    @Query("SELECT r FROM SaleRefund r WHERE r.id = :id AND r.tenantId = :tenantId")
    Optional<SaleRefund> findByIdAndTenantId(
            @Param("id") Long id,
            @Param("tenantId") Long tenantId);
}
