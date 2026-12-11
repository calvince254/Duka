package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByTenantIdAndProductIdOrderByPositionAsc(Long tenantId, Long productId);

    List<ProductImage> findByTenantIdAndProductIdInOrderByPositionAsc(Long tenantId, Collection<Long> productIds);

    Optional<ProductImage> findByIdAndTenantIdAndProductId(Long id, Long tenantId, Long productId);

    long countByTenantIdAndProductId(Long tenantId, Long productId);
}
