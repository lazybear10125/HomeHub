package com.buildingcare.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Applies idempotent PostgreSQL-only schema hardening (partial unique indexes and performance indexes)
 * without requiring destructive schema resets or breaking MySQL/H2 test compatibility.
 */
@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
public class PostgresSchemaHardener implements ApplicationRunner {

    private static final List<String> POSTGRES_MIGRATIONS = List.of(
            "V1__constraints_and_indexes.sql",
            "V2__utility_and_maintenance.sql",
            "V3__building_documents.sql",
            "V4__contracts_invoices_google_sheets.sql",
            "V5__nullable_resident_phone.sql",
            "V6__ai_utility_meter_and_tariffs.sql",
            "V7__floating_realtime_chat.sql",
            "V8__chat_enhancements.sql",
            "V9__hvac_smart_module.sql",
            "V10__building_zone_model.sql",
            "V11__finance_notifications_inspection_workforce.sql",
            "V12__invoice_active_period_key.sql",
            "V13__payment_locking_and_tx_ref.sql",
            "V14__residency_request_version.sql",
            "V15__fix_null_version_columns.sql"
    );

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        String product = detectDatabaseProduct();
        if (product.contains("postgresql")) {
            applyPostgresMigrations();
        } else if (product.contains("mysql") || product.contains("mariadb")) {
            applyMysqlNullableCompatibility();
        }
    }

    private void applyMysqlNullableCompatibility() {
        try {
            jdbcTemplate.execute(
                    "ALTER TABLE utility_meter_readings MODIFY COLUMN current_index DECIMAL(12, 2) NULL, MODIFY COLUMN recorded_at DATETIME NULL"
            );
        } catch (RuntimeException ex) {
            log.warn("Non-fatal warning while ensuring nullable utility meter columns on MySQL/MariaDB: {}",
                    ex.getMessage());
        }
    }

    public void applyPostgresMigrations() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS app_schema_migrations (
                    version VARCHAR(120) PRIMARY KEY,
                    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);

        for (String scriptName : POSTGRES_MIGRATIONS) {
            Integer alreadyApplied = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM app_schema_migrations WHERE version = ?",
                    Integer.class,
                    scriptName
            );
            if (alreadyApplied != null && alreadyApplied > 0) {
                continue;
            }
            if (applyScript("db/migration/postgresql/" + scriptName)) {
                jdbcTemplate.update(
                        "INSERT INTO app_schema_migrations (version) VALUES (?)",
                        scriptName
                );
                log.info("Applied PostgreSQL schema migration script: {}", scriptName);
            } else {
                log.error("PostgreSQL schema migration script {} had statement errors and was NOT marked as applied",
                        scriptName);
            }
        }
    }

    private boolean applyScript(String classpathLocation) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        try {
            String rawSql = resource.getContentAsString(StandardCharsets.UTF_8);
            return executeScriptSql(classpathLocation, rawSql);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read migration script: " + classpathLocation, ex);
        }
    }

    public boolean applyInlineMigration(String version, String rawSql) {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS app_schema_migrations (
                    version VARCHAR(120) PRIMARY KEY,
                    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);
        Integer alreadyApplied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_schema_migrations WHERE version = ?",
                Integer.class,
                version
        );
        if (alreadyApplied != null && alreadyApplied > 0) {
            return true;
        }
        if (executeScriptSql(version, rawSql)) {
            jdbcTemplate.update("INSERT INTO app_schema_migrations (version) VALUES (?)", version);
            return true;
        }
        return false;
    }

    private boolean executeScriptSql(String scriptName, String rawSql) {
        boolean allSucceeded = true;
        for (String statement : splitSqlStatements(rawSql)) {
            try {
                jdbcTemplate.execute(statement);
            } catch (RuntimeException ex) {
                allSucceeded = false;
                log.error("PostgreSQL migration statement failed in [{}] ([{}]): {}",
                        scriptName, abbreviate(statement), ex.getMessage());
            }
        }
        return allSucceeded;
    }

    public static List<String> splitSqlStatements(String rawSql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : rawSql.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                String sql = current.toString().trim();
                sql = sql.substring(0, sql.length() - 1).trim();
                if (!sql.isEmpty()) {
                    statements.add(sql);
                }
                current.setLength(0);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }

    private String detectDatabaseProduct() {
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            return product != null ? product.toLowerCase() : "";
        } catch (SQLException ex) {
            log.warn("Unable to inspect database product name: {}", ex.getMessage());
            return "";
        }
    }

    private String abbreviate(String sql) {
        String singleLine = sql.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= 90 ? singleLine : singleLine.substring(0, 87) + "...";
    }
}
