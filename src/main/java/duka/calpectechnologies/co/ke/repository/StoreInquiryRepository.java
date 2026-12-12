package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.StoreInquiry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StoreInquiryRepository extends JpaRepository<StoreInquiry, Long> {

    @Query("SELECT i FROM StoreInquiry i WHERE i.id = :id AND i.tenantId = :tenantId")
    Optional<StoreInquiry> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Query("SELECT i FROM StoreInquiry i WHERE i.tenantId = :tenantId " +
           "AND (:status IS NULL OR i.status = :status) " +
           "AND (:search IS NULL " +
           "  OR LOWER(i.customerName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(i.customerEmail) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(i.customerPhone) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(i.referenceNumber) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<StoreInquiry> searchInquiries(@Param("tenantId") Long tenantId,
                                       @Param("status") StoreInquiry.Status status,
                                       @Param("search") String search,
                                       Pageable pageable);

    @Query("SELECT COUNT(i) FROM StoreInquiry i WHERE i.tenantId = :tenantId AND i.status = :status")
    long countByTenantIdAndStatus(@Param("tenantId") Long tenantId,
                                  @Param("status") StoreInquiry.Status status);
}
