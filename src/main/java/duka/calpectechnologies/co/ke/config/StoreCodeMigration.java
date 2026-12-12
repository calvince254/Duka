package duka.calpectechnologies.co.ke.config;

import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.service.StoreTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Gives every existing tenant its public store code and makes the database
 * itself reject duplicates, so no two shops can ever share a storefront link.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StoreCodeMigration implements ApplicationRunner {

    private final TenantRepository tenantRepository;
    private final StoreTokenService storeTokenService;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Tenant> missing = tenantRepository.findAll().stream()
                .filter(tenant -> tenant.getStoreCode() == null || tenant.getStoreCode().isBlank())
                .toList();
        if (!missing.isEmpty()) {
            for (Tenant tenant : missing) {
                tenant.setStoreCode(storeTokenService.create(tenant.getId()));
            }
            tenantRepository.saveAll(missing);
            log.info("Assigned unique store codes to {} existing tenants", missing.size());
        }
        ensureUniqueIndex();
    }

    private void ensureUniqueIndex() {
        Integer existing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'tenants' "
                        + "AND column_name = 'store_code' AND non_unique = 0",
                Integer.class);
        if (existing != null && existing > 0) {
            return;
        }
        try {
            jdbcTemplate.execute(
                    "ALTER TABLE tenants ADD UNIQUE INDEX uk_tenants_store_code (store_code)");
            log.info("Added unique index on tenants.store_code");
        } catch (Exception e) {
            log.warn("Could not add unique index on tenants.store_code: {}", e.getMessage());
        }
    }
}
