package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.SaleLotAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaleLotAllocationRepository extends JpaRepository<SaleLotAllocation, Long> {

    List<SaleLotAllocation> findByTenantIdAndSaleId(Long tenantId, Long saleId);
}
