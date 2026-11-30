package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Opens a real JDBC connection to the database server to prove that the URL and credentials work. The server's
 * maintenance database is used so that a not yet existing target database does not fail validation.
 */
public class JdbcDatabaseConnectionValidator implements DatabaseConnectionValidator {

    private static final int TIMEOUT_SECONDS = 10;

    @Override
    public void validate(DatabaseSettings settings) {
        if (!canConnect(settings.serverJdbcUrl(), settings) && !canConnect(settings.jdbcUrl(), settings)) {
            throw new BootstrapException(failureMessage());
        }
    }

    private static boolean canConnect(String url, DatabaseSettings settings) {
        Properties properties = new Properties();
        properties.setProperty("user", settings.user());
        properties.setProperty("password", settings.password());
        properties.setProperty("loginTimeout", String.valueOf(TIMEOUT_SECONDS));
        try (Connection connection = DriverManager.getConnection(url, properties)) {
            return connection.isValid(TIMEOUT_SECONDS);
        } catch (SQLException e) {
            // The cause is deliberately not attached: drivers may echo connection details.
            return false;
        }
    }

    private static String failureMessage() {
        return "Cannot connect to the database server: check DB_URL, DB_NAME, DB_USER and DB_PWD, "
                + "and that the server is reachable";
    }
}
