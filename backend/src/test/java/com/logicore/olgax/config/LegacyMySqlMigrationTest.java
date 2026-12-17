package com.logicore.olgax.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "OLGAX_DISPOSABLE_LEGACY_DB_URL", matches = ".+")
@SpringBootTest(properties = "app.demo-seed.enabled=false")
class LegacyMySqlMigrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void initializeLegacySchema(DynamicPropertyRegistry registry) throws SQLException {
        String url = System.getenv("OLGAX_DISPOSABLE_LEGACY_DB_URL");
        String user = System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", "root");
        String password = System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", "");
        try (var connection = DriverManager.getConnection(url, user, password);
             var sql = connection.createStatement();
             var tables = sql.executeQuery("SHOW TABLES")) {
            if (!tables.next()) {
                ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V1__baseline_schema.sql"));
                seedLegacySchema(connection);
            }
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.flyway.baseline-on-migrate", () -> true);
    }

    private static void seedLegacySchema(java.sql.Connection connection) throws SQLException {
        try (var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO organizations (id, name, currency, created_at)
                    VALUES (1, 'Legacy agency', 'USD', NOW()), (2, 'Other organization', 'EUR', NOW())
                    """);
            sql.executeUpdate("""
                    INSERT INTO users (id, organization_id, full_name, email, password_hash, role, status,
                        email_verified, face_enrolled, created_at)
                    VALUES (1, 1, 'Owner', 'legacy@example.test', 'fixture', 'ADMIN', 'ACTIVE', 1, 0, NOW()),
                           (2, 1, 'Client', 'legacy@example.test', 'fixture', 'CLIENT', 'ACTIVE', 1, 0, NOW())
                    """);
            sql.executeUpdate("""
                    INSERT INTO clients (id, organization_id, portal_user_id, name, late_payment_count, created_at)
                    VALUES (1, 1, 2, 'Legacy client', 0, NOW())
                    """);
            sql.executeUpdate("""
                    INSERT INTO invoices (id, organization_id, client_id, invoice_number, issue_date, due_date,
                        status, subtotal, discount_total, tax_total, grand_total, amount_paid, created_at)
                    VALUES (1, 1, 1, 'LEGACY-1', '2024-01-05', '2024-02-05',
                        'PARTIALLY_PAID', 100, 0, 0, 100, 40, NOW())
                    """);
            sql.executeUpdate("""
                    INSERT INTO payments (id, organization_id, invoice_id, amount, payment_method,
                        status, payment_date, is_anomaly)
                    VALUES (1, 1, 1, 40, 'BANK_TRANSFER', 'PARTIAL', '2024-01-15', 0)
                    """);
        }
    }

    @Test
    void preservesInvoiceHistoryAndExistingPortalLinks() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM branches WHERE default_branch", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM memberships WHERE organization_id = 1", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT portal_user_id FROM clients WHERE id = 1", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT amount_paid FROM invoices WHERE invoice_number = 'LEGACY-1'", BigDecimal.class))
                .isEqualByComparingTo("40");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM invoices i JOIN branches b ON b.id = i.branch_id
                JOIN payments p ON p.invoice_id = i.id AND p.branch_id = i.branch_id
                WHERE i.invoice_number = 'LEGACY-1' AND b.organization_id = i.organization_id
                    AND i.issued_currency = 'USD' AND i.published_at IS NOT NULL
                """, Long.class)).isEqualTo(1L);
    }
}
