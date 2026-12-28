package com.buildingcare;

import com.buildingcare.config.PostgresSchemaHardener;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P05SchemaValidationReproductionTest {

    @Test
    @DisplayName("Fresh MySQL-mode database initialized from database/apartment_management.sql passes Hibernate ddl-auto=validate")
    void apartmentManagementSqlPassesHibernateValidate() throws Exception {
        Path sqlPath = Path.of("../database/apartment_management.sql").toAbsolutePath().normalize();
        String rawSql = Files.readString(sqlPath);

        String url = "jdbc:h2:mem:p05_mysql_validate_" + System.nanoTime()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url, "sa", "");
        dataSource.setDriverClassName("org.h2.Driver");

        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            List<String> stmts = toH2MysqlStatements(rawSql);
            for (String statement : stmts) {
                stmt.execute(statement);
            }
            var rs = stmt.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'");
            if (rs.next()) {
                System.out.println("P05 H2 PUBLIC TABLE COUNT = " + rs.getInt(1) + ", stmts=" + stmts.size());
            }
        }

        LocalContainerEntityManagerFactoryBean emfBean = new LocalContainerEntityManagerFactoryBean();
        emfBean.setDataSource(dataSource);
        emfBean.setPackagesToScan("com.buildingcare.entity");
        emfBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Properties jpaProps = new Properties();
        jpaProps.put("hibernate.hbm2ddl.auto", "validate");
        emfBean.setJpaProperties(jpaProps);

        assertDoesNotThrow(() -> {
            emfBean.afterPropertiesSet();
            EntityManagerFactory emf = emfBean.getObject();
            if (emf != null) {
                emf.close();
            }
        });
    }

    @Test
    @DisplayName("PostgresSchemaHardener applies V1-V11 migrations idempotently and V11 exists for both MySQL and PostgreSQL")
    void postgresSchemaHardenerAppliesV1ToV11Idempotently() {
        assertTrue(new ClassPathResource("db/migration/mysql/V11__finance_notifications_inspection_workforce.sql").exists());
        assertTrue(new ClassPathResource("db/migration/postgresql/V11__finance_notifications_inspection_workforce.sql").exists());

        String url = "jdbc:h2:mem:p05_pg_migrations_" + System.nanoTime()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource ds = new DriverManagerDataSource(url, "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        PostgresSchemaHardener hardener = new PostgresSchemaHardener(ds, jdbc);
        assertDoesNotThrow(hardener::applyPostgresMigrations);
        assertDoesNotThrow(hardener::applyPostgresMigrations);

        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app_schema_migrations", Integer.class);
        assertEquals(11, count);
    }

    private static List<String> toH2MysqlStatements(String rawSql) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : rawSql.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--") || trimmed.startsWith("/*") || trimmed.startsWith("*/")) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                String sql = current.toString().trim();
                current.setLength(0);
                sql = sql.substring(0, sql.length() - 1).trim();
                String upper = sql.toUpperCase();
                if (upper.startsWith("CREATE DATABASE")
                        || upper.startsWith("USE ")
                        || upper.startsWith("SET NAMES")
                        || upper.startsWith("SET FOREIGN_KEY_CHECKS")) {
                    continue;
                }
                sql = sql.replaceAll("(?i)\\s+ENGINE\\s*=\\s*InnoDB[^;]*", "");
                sql = sql.replaceAll("(?i)\\s+ON\\s+UPDATE\\s+CURRENT_TIMESTAMP", "");
                sql = sql.replaceAll("(?i)\\bTINYINT\\(1\\)", "BOOLEAN");
                sql = sql.replaceAll("(?i)\\bLONGTEXT\\b", "CLOB");
                sql = sql.replaceAll("(?i)\\bJSON\\b", "TEXT");
                out.add(sql);
            }
        }
        return out;
    }
}
