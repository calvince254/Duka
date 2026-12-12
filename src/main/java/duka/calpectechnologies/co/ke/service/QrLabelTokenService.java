package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.entity.QrLabelToken;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.repository.QrLabelTokenRepository;
import duka.calpectechnologies.co.ke.repository.StockLotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Issues and resolves the price-bound QR tokens printed on labels. A token is
 * only created while stock exists at the selling price it is printed for; once
 * created it keeps resolving to that price.
 */
@Service
@RequiredArgsConstructor
public class QrLabelTokenService {

    private final QrLabelTokenRepository qrLabelTokenRepository;
    private final StockLotRepository stockLotRepository;
    private final QrCodeTokenService qrCodeTokenService;

    /** Units still on hand at a selling price. */
    @Transactional(readOnly = true)
    public int remainingAtPrice(Long tenantId, Long productId, BigDecimal sellingPrice) {
        if (sellingPrice == null) {
            return 0;
        }
        return (int) stockLotRepository.sumRemainingAtPrice(tenantId, productId, sellingPrice);
    }

    /**
     * Token to print on labels for one product at one selling price. The price must
     * match an open batch; the token is reused for later reprints of the same price.
     */
    @Transactional
    public QrLabelToken getOrCreate(Long tenantId, Long productId, BigDecimal sellingPrice) {
        if (sellingPrice == null || sellingPrice.signum() <= 0) {
            throw new BadRequestException("Choose a valid stock price to label");
        }
        if (remainingAtPrice(tenantId, productId, sellingPrice) < 1) {
            throw new BadRequestException("No stock left at " + sellingPrice.toPlainString() + " to label");
        }
        return qrLabelTokenRepository
                .findByTenantIdAndProductIdAndSellingPrice(tenantId, productId, sellingPrice)
                .orElseGet(() -> create(tenantId, productId, sellingPrice));
    }

    @Transactional
    public QrLabelToken resolve(String qrToken, Long tenantId) {
        return qrLabelTokenRepository.findByQrTokenAndTenantId(qrToken, tenantId)
                .orElse(null);
    }

    private QrLabelToken create(Long tenantId, Long productId, BigDecimal sellingPrice) {
        QrLabelToken token = QrLabelToken.builder()
                .tenantId(tenantId)
                .productId(productId)
                .sellingPrice(sellingPrice)
                .qrToken(qrCodeTokenService.createToken(tenantId))
                .build();
        try {
            return qrLabelTokenRepository.saveAndFlush(token);
        } catch (DataIntegrityViolationException race) {
            return qrLabelTokenRepository
                    .findByTenantIdAndProductIdAndSellingPrice(tenantId, productId, sellingPrice)
                    .orElseThrow(() -> race);
        }
    }
}
