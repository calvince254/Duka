package duka.calpectechnologies.co.ke.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Hibernate's ddl-auto=update never widens existing columns, so installs
 * created with the old decimal(5,2) commission columns would round small
 * pay-as-you-use rates (e.g. 0.0007%) down to zero.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CommissionPrecisionMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureColumnType("subscription_packages", "commission_percent",
                "decimal(7,4)", "DECIMAL(7,4) NULL");
        ensureColumnType("subscriptions", "commission_percent",
                "decimal(7,4)", "DECIMAL(7,4) NULL");
        ensureColumnType("sales", "platform_commission",
                "decimal(14,4)", "DECIMAL(14,4) NULL");
    }

    private void ensureColumnType(String table, String column,
                                  String expectedType, String definition) {
        List<String> current = jdbcTemplate.queryForList(
                "SELECT column_type FROM information_schema.columns " +
                        "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                String.class, table, column);
        if (current.isEmpty() || expectedType.equalsIgnoreCase(current.get(0))) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE " + table + " MODIFY " + column + " " + definition);
        log.info("Widened {}.{} from {} to {}", table, column, current.get(0), expectedType);
    }
}
