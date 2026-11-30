package org.codekraken.doc4ai.bootstrap.dto;

/** Production database settings; {@code serverAddress} is {@code host:port} only. */
public record DatabaseSettings(DatabaseVendor vendor, String serverAddress, String databaseName, String user,
        String password) {

    /** JDBC URL of the target database. */
    public String jdbcUrl() {
        return vendor.jdbcPrefix() + serverAddress + "/" + databaseName;
    }

    /** JDBC URL of the server's maintenance database: {@code postgres} for Postgres, no schema for MySQL. */
    public String serverJdbcUrl() {
        return vendor.jdbcPrefix() + serverAddress + "/" + (vendor == DatabaseVendor.POSTGRES ? "postgres" : "");
    }

    /** Never prints the password. */
    @Override
    public String toString() {
        return "DatabaseSettings[vendor=" + vendor + ", serverAddress=" + serverAddress + ", databaseName="
                + databaseName + ", user=" + user + ", ******]";
    }
}
