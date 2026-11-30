package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class JdbcDatabaseProvisionerPostgresTests {

    private static final String LOW_USER = "lowpriv";
    private static final String LOW_PASSWORD = "LowPrivPwd#1";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    private static String server() {
        return POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432);
    }

    private static String urlFor(String database) {
        return "jdbc:postgresql://" + server() + "/" + database;
    }

    private static DatabaseSettings adminSettings(String database) {
        return new DatabaseSettings(DatabaseVendor.POSTGRES, server(), database, POSTGRES.getUsername(),
                POSTGRES.getPassword());
    }

    private static Connection connect(String database, String user, String password) throws SQLException {
        return DriverManager.getConnection(urlFor(database), user, password);
    }

    private static boolean databaseExists(String name) throws SQLException {
        try (Connection c = connect("postgres", POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement s = c.createStatement();
                var rs = s.executeQuery("select count(*) from pg_database where datname = '" + name + "'")) {
            rs.next();
            return rs.getInt(1) == 1;
        }
    }

    @Test
    @DisplayName("OUT-7: a missing database is created and can then be connected to")
    void shouldCreateDatabase_whenMissing() throws SQLException {
        assertThat(databaseExists("test_db_doc4ai")).isFalse();

        new JdbcDatabaseProvisioner().ensureDatabaseExists(adminSettings("test_db_doc4ai"));

        assertThat(databaseExists("test_db_doc4ai")).isTrue();
        try (Connection c = connect("test_db_doc4ai", POSTGRES.getUsername(), POSTGRES.getPassword())) {
            assertThat(c.isValid(5)).isTrue();
        }
    }

    @Test
    @DisplayName("OUT-8: an existing database keeps its data and running again does not fail")
    void shouldLeaveDatabaseUntouched_whenAlreadyExists() throws SQLException {
        try (Connection c = connect("postgres", POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement s = c.createStatement()) {
            s.execute("create database existing_doc4ai");
        }
        try (Connection c = connect("existing_doc4ai", POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement s = c.createStatement()) {
            s.execute("create table keep_me(id int)");
            s.execute("insert into keep_me values (42)");
        }

        new JdbcDatabaseProvisioner().ensureDatabaseExists(adminSettings("existing_doc4ai"));
        new JdbcDatabaseProvisioner().ensureDatabaseExists(adminSettings("existing_doc4ai"));

        try (Connection c = connect("existing_doc4ai", POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement s = c.createStatement();
                var rs = s.executeQuery("select id from keep_me")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getInt(1)).isEqualTo(42);
        }
    }

    @Test
    @DisplayName("OUT-9: a user without the create privilege gets a clear error and no database is created")
    void shouldFailClearly_whenUserMayNotCreateDatabase() throws SQLException {
        try (Connection c = connect("postgres", POSTGRES.getUsername(), POSTGRES.getPassword());
                Statement s = c.createStatement()) {
            s.execute("create user " + LOW_USER + " password '" + LOW_PASSWORD + "' nocreatedb");
        }
        DatabaseSettings lowPrivileged = new DatabaseSettings(DatabaseVendor.POSTGRES, server(), "denied_doc4ai",
                LOW_USER, LOW_PASSWORD);

        assertThatThrownBy(() -> new JdbcDatabaseProvisioner().ensureDatabaseExists(lowPrivileged))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("denied_doc4ai")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(LOW_PASSWORD));

        assertThat(databaseExists("denied_doc4ai")).isFalse();
    }
}
