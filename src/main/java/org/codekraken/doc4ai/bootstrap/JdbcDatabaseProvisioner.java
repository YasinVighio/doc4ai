package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.regex.Pattern;

/** Creates the target database through the server's maintenance database when it is absent. */
public class JdbcDatabaseProvisioner implements DatabaseProvisioner {

    private static final int TIMEOUT_SECONDS = 10;
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_]+");

    @Override
    public void ensureDatabaseExists(DatabaseSettings settings) {
        String name = settings.databaseName();
        if (name == null || !SAFE_NAME.matcher(name).matches()) {
            throw new BootstrapException("DB_NAME may contain only letters, digits and _");
        }
        try (Connection connection = DriverManager.getConnection(settings.serverJdbcUrl(), properties(settings))) {
            if (!exists(connection, settings.vendor(), name)) {
                create(connection, settings.vendor(), name);
            }
        } catch (SQLException e) {
            // The cause is deliberately not attached: drivers may echo connection details.
            throw new BootstrapException("Cannot create database " + name
                    + ": check that DB_USER may create databases or create the database manually");
        }
    }

    private static boolean exists(Connection connection, DatabaseVendor vendor, String name) throws SQLException {
        String sql = vendor == DatabaseVendor.POSTGRES
                ? "SELECT 1 FROM pg_database WHERE datname = ?"
                : "SELECT 1 FROM information_schema.schemata WHERE schema_name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static void create(Connection connection, DatabaseVendor vendor, String name) throws SQLException {
        String sql = vendor == DatabaseVendor.POSTGRES
                ? "CREATE DATABASE \"" + name + "\""
                : "CREATE DATABASE `" + name + "` CHARACTER SET utf8mb4";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static Properties properties(DatabaseSettings settings) {
        Properties properties = new Properties();
        properties.setProperty("user", settings.user());
        properties.setProperty("password", settings.password());
        properties.setProperty("loginTimeout", String.valueOf(TIMEOUT_SECONDS));
        return properties;
    }
}
