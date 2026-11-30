package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DatabaseSettingsTests {

    @Test
    @DisplayName("OUT-19: Postgres JDBC URL targets the given server and database")
    void shouldBuildPostgresJdbcUrl_whenServerAndNameGiven() {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.POSTGRES, "localhost:1234",
                "test_db_doc4ai", "app", "p");

        assertThat(settings.jdbcUrl()).isEqualTo("jdbc:postgresql://localhost:1234/test_db_doc4ai");
    }

    @Test
    @DisplayName("OUT-19: MySQL JDBC URL targets the given server and database")
    void shouldBuildMysqlJdbcUrl_whenServerAndNameGiven() {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.MYSQL, "localhost:1234",
                "test_db_doc4ai", "app", "p");

        assertThat(settings.jdbcUrl()).isEqualTo("jdbc:mysql://localhost:1234/test_db_doc4ai");
    }

    @Test
    @DisplayName("OUT-7: Postgres maintenance URL uses the postgres database")
    void shouldBuildPostgresServerUrl_whenMaintenanceConnectionNeeded() {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.POSTGRES, "localhost:1234",
                "test_db_doc4ai", "app", "p");

        assertThat(settings.serverJdbcUrl()).isEqualTo("jdbc:postgresql://localhost:1234/postgres");
    }

    @Test
    @DisplayName("OUT-7: MySQL maintenance URL has no schema")
    void shouldBuildMysqlServerUrl_whenMaintenanceConnectionNeeded() {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.MYSQL, "localhost:1234",
                "test_db_doc4ai", "app", "p");

        assertThat(settings.serverJdbcUrl()).matches("jdbc:mysql://localhost:1234/?");
    }
}
