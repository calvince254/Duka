package duka.calpectechnologies.co.ke.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Older audit rows only carried the product id. Fill in the product name so the
 * audit trail shows a readable label instead of "product #id".
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditLogLabelMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            int updated = jdbcTemplate.update(
                    "UPDATE audit_logs a "
                            + "JOIN products p ON p.id = a.entity_id AND p.tenant_id = a.tenant_id "
                            + "SET a.entity_label = LEFT(p.name, 200) "
                            + "WHERE a.entity_type = 'product' AND a.entity_id IS NOT NULL "
                            + "AND (a.entity_label IS NULL OR a.entity_label = '')");
            if (updated > 0) {
                log.info("Backfilled product names for {} audit log entries", updated);
            }
        } catch (Exception ex) {
            log.warn("Could not backfill audit log product labels: {}", ex.getMessage());
        }
    }
}
