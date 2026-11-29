package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Opens a real JDBC connection to prove that the URL and credentials work. */
public class JdbcDatabaseConnectionValidator implements DatabaseConnectionValidator {

    private static final int TIMEOUT_SECONDS = 10;

    @Override
    public void validate(DatabaseSettings settings) {
        Properties properties = new Properties();
        properties.setProperty("user", settings.user());
        properties.setProperty("password", settings.password());
        properties.setProperty("loginTimeout", String.valueOf(TIMEOUT_SECONDS));
        try (Connection connection = DriverManager.getConnection(settings.url(), properties)) {
            if (!connection.isValid(TIMEOUT_SECONDS)) {
                throw new BootstrapException(failureMessage());
            }
        } catch (SQLException e) {
            // The cause is deliberately not attached: drivers may echo connection details.
            throw new BootstrapException(failureMessage());
        }
    }

    private static String failureMessage() {
        return "Cannot connect to the PostgreSQL database: check POSTGRES_DB_URL, POSTGRES_DB_USER "
                + "and POSTGRES_DB_PWD, and that the database is reachable";
    }
}
