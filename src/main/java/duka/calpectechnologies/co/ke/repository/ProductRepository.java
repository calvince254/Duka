package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    
    List<Product> findAllByTenantIdAndActiveTrue(Long tenantId);

    List<Product> findAllByTenantIdAndActiveTrueAndOnlineTrue(Long tenantId);

    // Public directory search: every shop's online products in one pass.
    List<Product> findAllByActiveTrueAndOnlineTrue();

    List<Product> findAllByTenantIdAndGroupName(Long tenantId, String groupName);

    List<Product> findAllByTenantId(Long tenantId);
    
    List<Product> findAllByTenantIdAndActiveTrueAndStockedTrueOrderByNameAsc(Long tenantId);
    
    @Query("SELECT p FROM Product p WHERE p.id = :id AND p.tenantId = :tenantId")
    Optional<Product> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);

    // Row lock held while a photo slot is chosen, so simultaneous uploads cannot
    // exceed the three-photo limit or reuse a slot.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id AND p.tenantId = :tenantId")
    Optional<Product> findForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    // Locks every product a sale touches in one statement. Always request ids
    // in ascending order so concurrent sales cannot deadlock each other.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids AND p.tenantId = :tenantId ORDER BY p.id ASC")
    List<Product> findAllForUpdate(@Param("ids") List<Long> ids, @Param("tenantId") Long tenantId);
    
    @Query("SELECT p FROM Product p WHERE p.qrCodeValue = :qrCode AND p.tenantId = :tenantId")
    Optional<Product> findByQrCodeValueAndTenantId(@Param("qrCode") String qrCode, @Param("tenantId") Long tenantId);
    
    @Query("SELECT p FROM Product p WHERE p.qrCodeValue = :qrCode")
    Optional<Product> findByQrCodeValue(@Param("qrCode") String qrCode);
    
    @Query("SELECT p FROM Product p WHERE p.tenantId = :tenantId AND p.quantity <= :threshold AND p.active = true AND p.stocked = true")
    List<Product> findLowStockProducts(@Param("tenantId") Long tenantId, @Param("threshold") Integer threshold);
    
    @Query("SELECT p FROM Product p WHERE p.tenantId = :tenantId AND p.category = :category AND p.active = true")
    List<Product> findByTenantIdAndCategory(@Param("tenantId") Long tenantId, @Param("category") String category);
    
    @Query("SELECT p FROM Product p WHERE p.tenantId = :tenantId AND LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')) AND p.active = true")
    List<Product> searchByName(@Param("tenantId") Long tenantId, @Param("search") String search);
    
    @Query("SELECT MAX(p.id) FROM Product p WHERE p.tenantId = :tenantId")
    Long findMaxProductIdByTenantId(@Param("tenantId") Long tenantId);
    
    @Query("SELECT DISTINCT p.category FROM Product p WHERE p.tenantId = :tenantId AND p.category IS NOT NULL")
    List<String> findDistinctCategoriesByTenantId(@Param("tenantId") Long tenantId);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);
    
    @Modifying
    @Query("UPDATE Product p SET p.quantity = p.quantity + :delta WHERE p.id = :productId AND p.tenantId = :tenantId")
    int updateStockDelta(@Param("productId") Long productId, @Param("tenantId") Long tenantId, @Param("delta") Integer delta);
    
    // Additional methods for sync and dashboard
    @Query("SELECT p FROM Product p WHERE p.tenantId = :tenantId AND p.active = true")
    List<Product> findByTenantIdAndActiveTrue(@Param("tenantId") Long tenantId);
    
    @Query("SELECT p FROM Product p WHERE p.tenantId = :tenantId AND p.updatedAt > :since")
    List<Product> findByTenantIdAndUpdatedAtAfter(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);
    
    @Query("SELECT COUNT(p) FROM Product p WHERE p.tenantId = :tenantId AND p.active = true")
    long countByTenantIdAndActiveTrue(@Param("tenantId") Long tenantId);
    
    @Query("SELECT COUNT(p) FROM Product p WHERE p.tenantId = :tenantId AND p.quantity < :threshold AND p.active = true AND p.stocked = true")
    long countByTenantIdAndQuantityLessThanAndActiveTrue(@Param("tenantId") Long tenantId, @Param("threshold") int threshold);
    
    @Query("SELECT COUNT(p) FROM Product p WHERE p.tenantId = :tenantId AND p.quantity = :quantity AND p.active = true AND p.stocked = true")
    long countByTenantIdAndQuantityAndActiveTrue(@Param("tenantId") Long tenantId, @Param("quantity") int quantity);
}
