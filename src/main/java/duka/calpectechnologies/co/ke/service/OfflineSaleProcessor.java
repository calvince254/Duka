package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.SaleRequest;
import duka.calpectechnologies.co.ke.dto.SaleResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Each offline sale gets its own transaction so one failed upload cannot mark
 * the whole sync batch rollback-only.
 */
@Service
@RequiredArgsConstructor
public class OfflineSaleProcessor {

    private final SaleService saleService;

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public SaleResponse process(SaleRequest request, Long userId, Long tenantId) {
        return saleService.createSale(request, userId, tenantId);
    }
}
