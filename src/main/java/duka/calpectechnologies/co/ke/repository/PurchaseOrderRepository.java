package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.PurchaseOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    
    Page<PurchaseOrder> findByTenantId(Long tenantId, Pageable pageable);
    
    Optional<PurchaseOrder> findByIdAndTenantId(Long id, Long tenantId);
    
    Optional<PurchaseOrder> findByReferenceNumberAndTenantId(String referenceNumber, Long tenantId);
    
    List<PurchaseOrder> findByTenantIdAndStatus(Long tenantId, PurchaseOrder.PurchaseOrderStatus status);
    
    @Query("SELECT po FROM PurchaseOrder po WHERE po.tenantId = :tenantId " +
           "AND (:status IS NULL OR po.status = :status) " +
           "AND (:supplierName IS NULL OR LOWER(po.supplierName) LIKE LOWER(CONCAT('%', :supplierName, '%'))) " +
           "AND (:startDate IS NULL OR po.createdAt >= :startDate) " +
           "AND (:endDate IS NULL OR po.createdAt <= :endDate)")
    Page<PurchaseOrder> searchOrders(@Param("tenantId") Long tenantId,
                                     @Param("status") PurchaseOrder.PurchaseOrderStatus status,
                                     @Param("supplierName") String supplierName,
                                     @Param("startDate") LocalDateTime startDate,
                                     @Param("endDate") LocalDateTime endDate,
                                     Pageable pageable);
    
    @Query("SELECT COUNT(po) FROM PurchaseOrder po WHERE po.tenantId = :tenantId AND po.status = :status")
    long countByTenantIdAndStatus(@Param("tenantId") Long tenantId, @Param("status") PurchaseOrder.PurchaseOrderStatus status);
}
