package duka.calpectechnologies.co.ke.config;

import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Products created before the Products/Inventory split have a null stocked flag.
 * They were all managed from the old inventory screen, so keep them visible in
 * Inventory. Products added later start unstocked until their first restock.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryStockMigration implements ApplicationRunner {

    private final ProductRepository productRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Product> legacy = productRepository.findAll().stream()
                .filter(product -> product.getStocked() == null)
                .toList();

        if (legacy.isEmpty()) {
            return;
        }

        for (Product product : legacy) {
            product.setStocked(true);
        }
        productRepository.saveAll(legacy);

        log.info("Marked {} pre-split products as stocked for inventory tracking", legacy.size());
    }
}
