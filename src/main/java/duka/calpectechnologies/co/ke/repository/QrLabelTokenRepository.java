package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.QrLabelToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface QrLabelTokenRepository extends JpaRepository<QrLabelToken, Long> {

    Optional<QrLabelToken> findByQrTokenAndTenantId(String qrToken, Long tenantId);

    Optional<QrLabelToken> findByTenantIdAndProductIdAndSellingPrice(Long tenantId, Long productId,
                                                                     BigDecimal sellingPrice);
}
