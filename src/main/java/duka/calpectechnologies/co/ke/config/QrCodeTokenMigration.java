package duka.calpectechnologies.co.ke.config;

import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.service.QrCodeTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Replaces legacy or outdated QR values (T004-P00002, DK1. AES tokens) with the
 * current short signed tenant tokens. The label counter is reset so every unit
 * can be reprinted with the new codes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QrCodeTokenMigration implements ApplicationRunner {

    private final ProductRepository productRepository;
    private final QrCodeTokenService qrCodeTokenService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Product> legacy = productRepository.findAll().stream()
                .filter(product -> !qrCodeTokenService.isToken(product.getQrCodeValue()))
                .toList();

        if (legacy.isEmpty()) {
            return;
        }

        for (Product product : legacy) {
            product.setQrCodeValue(qrCodeTokenService.createToken(product.getTenantId()));
            product.setQrLabeledQty(0);
        }
        productRepository.saveAll(legacy);

        log.info("Upgraded {} QR codes to short signed tenant tokens; QR labels can be reprinted",
                legacy.size());
    }
}
