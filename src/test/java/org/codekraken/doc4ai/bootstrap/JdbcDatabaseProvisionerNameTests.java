package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class JdbcDatabaseProvisionerNameTests {

    private static final String PASSWORD = "DbSecretPwd#1";

    private final CountingDriver driver = new CountingDriver();

    @BeforeEach
    void registerDriver() throws SQLException {
        DriverManager.registerDriver(driver);
    }

    @AfterEach
    void deregisterDriver() throws SQLException {
        DriverManager.deregisterDriver(driver);
    }

    @ParameterizedTest
    @ValueSource(strings = {"bad-name", "a b", "x;drop database y", "a'b", "a`b", "na\u00efve", "a\"b", "db;--"})
    @DisplayName("OUT-10: a database name with unsafe characters is rejected before any SQL runs")
    void shouldRejectUnsafeName_whenCreatingDatabase(String name) {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.POSTGRES, "localhost:1234", name, "app",
                PASSWORD);

        assertThatThrownBy(() -> new JdbcDatabaseProvisioner().ensureDatabaseExists(settings))
                .isInstanceOf(BootstrapException.class)
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(PASSWORD));

        assertThat(driver.connectAttempts.get()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"POSTGRES", "MYSQL"})
    @DisplayName("OUT-10: unsafe names are rejected for both vendors")
    void shouldRejectUnsafeName_whenEitherVendor(DatabaseVendor vendor) {
        DatabaseSettings settings = new DatabaseSettings(vendor, "localhost:1234", "doc4ai;drop table x", "app",
                PASSWORD);

        assertThatThrownBy(() -> new JdbcDatabaseProvisioner().ensureDatabaseExists(settings))
                .isInstanceOf(BootstrapException.class);

        assertThat(driver.connectAttempts.get()).isZero();
    }

    /** Accepts Postgres and MySQL JDBC URLs, counts connection attempts and never connects. */
    private static final class CountingDriver implements Driver {

        final AtomicInteger connectAttempts = new AtomicInteger();

        @Override
        public Connection connect(String url, Properties info) {
            if (acceptsURL(url)) {
                connectAttempts.incrementAndGet();
            }
            return null;
        }

        @Override
        public boolean acceptsURL(String url) {
            return url != null && (url.startsWith("jdbc:postgresql:") || url.startsWith("jdbc:mysql:"));
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
            return new DriverPropertyInfo[0];
        }

        @Override
        public int getMajorVersion() {
            return 1;
        }

        @Override
        public int getMinorVersion() {
            return 0;
        }

        @Override
        public boolean jdbcCompliant() {
            return false;
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            throw new SQLFeatureNotSupportedException();
        }
    }
}
