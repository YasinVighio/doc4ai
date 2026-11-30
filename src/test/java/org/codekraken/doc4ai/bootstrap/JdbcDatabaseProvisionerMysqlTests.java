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
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class JdbcDatabaseProvisionerMysqlTests {

    private static final String ROOT = "root";
    private static final String LOW_USER = "lowpriv";
    private static final String LOW_PASSWORD = "LowPrivPwd#1";

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    private static String server() {
        return MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306);
    }

    private static String serverUrl() {
        return "jdbc:mysql://" + server() + "/";
    }

    private static DatabaseSettings rootSettings(String database) {
        return new DatabaseSettings(DatabaseVendor.MYSQL, server(), database, ROOT, MYSQL.getPassword());
    }

    private static Connection rootConnection(String database) throws SQLException {
        return DriverManager.getConnection(serverUrl() + database, ROOT, MYSQL.getPassword());
    }

    private static boolean databaseExists(String name) throws SQLException {
        try (Connection c = rootConnection("");
                Statement s = c.createStatement();
                var rs = s.executeQuery("select count(*) from information_schema.schemata where schema_name = '"
                        + name + "'")) {
            rs.next();
            return rs.getInt(1) == 1;
        }
    }

    @Test
    @DisplayName("OUT-7: a missing database is created and can then be connected to")
    void shouldCreateDatabase_whenMissing() throws SQLException {
        assertThat(databaseExists("test_db_doc4ai")).isFalse();

        new JdbcDatabaseProvisioner().ensureDatabaseExists(rootSettings("test_db_doc4ai"));

        assertThat(databaseExists("test_db_doc4ai")).isTrue();
        try (Connection c = rootConnection("test_db_doc4ai")) {
            assertThat(c.isValid(5)).isTrue();
        }
    }

    @Test
    @DisplayName("OUT-8: an existing database keeps its data and running again does not fail")
    void shouldLeaveDatabaseUntouched_whenAlreadyExists() throws SQLException {
        try (Connection c = rootConnection(""); Statement s = c.createStatement()) {
            s.execute("create database existing_doc4ai");
        }
        try (Connection c = rootConnection("existing_doc4ai"); Statement s = c.createStatement()) {
            s.execute("create table keep_me(id int)");
            s.execute("insert into keep_me values (42)");
        }

        new JdbcDatabaseProvisioner().ensureDatabaseExists(rootSettings("existing_doc4ai"));
        new JdbcDatabaseProvisioner().ensureDatabaseExists(rootSettings("existing_doc4ai"));

        try (Connection c = rootConnection("existing_doc4ai");
                Statement s = c.createStatement();
                var rs = s.executeQuery("select id from keep_me")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getInt(1)).isEqualTo(42);
        }
    }

    @Test
    @DisplayName("OUT-9: a user without the create privilege gets a clear error and no database is created")
    void shouldFailClearly_whenUserMayNotCreateDatabase() throws SQLException {
        try (Connection c = rootConnection(""); Statement s = c.createStatement()) {
            s.execute("create user '" + LOW_USER + "'@'%' identified by '" + LOW_PASSWORD + "'");
        }
        DatabaseSettings lowPrivileged = new DatabaseSettings(DatabaseVendor.MYSQL, server(), "denied_doc4ai",
                LOW_USER, LOW_PASSWORD);

        assertThatThrownBy(() -> new JdbcDatabaseProvisioner().ensureDatabaseExists(lowPrivileged))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("denied_doc4ai")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(LOW_PASSWORD));

        assertThat(databaseExists("denied_doc4ai")).isFalse();
    }
}
