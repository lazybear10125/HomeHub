package com.buildingcare;

import com.buildingcare.config.PostgresSchemaHardener;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresSchemaHardenerTest {

    private JdbcTemplate createH2PostgresJdbc(String dbName) {
        String url = "jdbc:h2:mem:" + dbName + "_" + System.nanoTime()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource ds = new DriverManagerDataSource(url, "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        return new JdbcTemplate(ds);
    }

    @Test
    void failedStatementPreventsMarkingMigrationAsApplied() {
        JdbcTemplate jdbc = createH2PostgresJdbc("pg_fail_migration");
        PostgresSchemaHardener hardener = new PostgresSchemaHardener(jdbc.getDataSource(), jdbc);

        boolean applied = hardener.applyInlineMigration("V99__broken.sql", """
                CREATE TABLE IF NOT EXISTS test_ok (id BIGINT PRIMARY KEY);
                ALTER TABLE non_existent_table ADD COLUMN foo VARCHAR(20);
                """);

        assertThat(applied).isFalse();
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_schema_migrations WHERE version = 'V99__broken.sql'",
                Integer.class);
        assertThat(count).isZero();
    }

    @Test
    void v15ScriptExistsInBothDialectsAndBackfillsNullVersionsWhenTablesExist() throws Exception {
        assertThat(new ClassPathResource("db/migration/postgresql/V15__fix_null_version_columns.sql").exists()).isTrue();
        assertThat(new ClassPathResource("db/migration/mysql/V15__fix_null_version_columns.sql").exists()).isTrue();

        JdbcTemplate jdbc = createH2PostgresJdbc("pg_v15_migration");
        for (String table : new String[]{"payments", "residency_requests", "inspection_requests", "finance_notifications", "acceptance_records"}) {
            jdbc.execute("CREATE TABLE " + table + " (id BIGINT PRIMARY KEY, version BIGINT)");
            jdbc.execute("INSERT INTO " + table + " (id, version) VALUES (1, NULL)");
        }

        PostgresSchemaHardener hardener = new PostgresSchemaHardener(jdbc.getDataSource(), jdbc);
        String v15Sql = new ClassPathResource("db/migration/postgresql/V15__fix_null_version_columns.sql")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        boolean applied = hardener.applyInlineMigration("V15__fix_null_version_columns.sql", v15Sql);
        assertThat(applied).isTrue();
        assertThat(jdbc.queryForObject("SELECT version FROM payments WHERE id = 1", Long.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_schema_migrations WHERE version = 'V15__fix_null_version_columns.sql'",
                Integer.class)).isEqualTo(1);
    }
}
