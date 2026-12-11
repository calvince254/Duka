package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.StockMovement;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findByTenantIdAndProductIdOrderByCreatedAtDesc(
            Long tenantId, Long productId, Pageable pageable);
}
