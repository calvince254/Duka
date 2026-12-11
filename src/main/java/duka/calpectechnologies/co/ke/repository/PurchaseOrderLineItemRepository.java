package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.PurchaseOrderLineItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseOrderLineItemRepository extends JpaRepository<PurchaseOrderLineItem, Long> {
    
    List<PurchaseOrderLineItem> findByPurchaseOrderId(Long purchaseOrderId);
    
    void deleteByPurchaseOrderId(Long purchaseOrderId);
}
