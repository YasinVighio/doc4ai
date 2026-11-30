package org.codekraken.doc4ai.bootstrap.dto;

import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.util.Locale;

/** Database products supported in production. */
public enum DatabaseVendor {

    POSTGRES("org.postgresql.Driver", "jdbc:postgresql://"),
    MYSQL("com.mysql.cj.jdbc.Driver", "jdbc:mysql://");

    private final String driverClassName;
    private final String jdbcPrefix;

    DatabaseVendor(String driverClassName, String jdbcPrefix) {
        this.driverClassName = driverClassName;
        this.jdbcPrefix = jdbcPrefix;
    }

    /** JDBC URL start up to the server address, e.g. {@code jdbc:mysql://}. */
    public String jdbcPrefix() {
        return jdbcPrefix;
    }

    public String driverClassName() {
        return driverClassName;
    }

    /** Parses the {@code DB_VENDOR} value ({@code postgres} or {@code mysql}, any letter case). */
    public static DatabaseVendor fromValue(String value) {
        String normalized = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "postgres" -> POSTGRES;
            case "mysql" -> MYSQL;
            default -> throw new BootstrapException("Unsupported database vendor; use postgres or mysql");
        };
    }

    /** Maps the prompt answer: 1 is Postgres, 2 is MySQL. */
    public static DatabaseVendor fromChoice(String choice) {
        String normalized = choice == null ? "" : choice.strip();
        return switch (normalized) {
            case "1" -> POSTGRES;
            case "2" -> MYSQL;
            default -> throw new BootstrapException("Invalid choice; enter 1 for Postgres or 2 for MySQL");
        };
    }
}
