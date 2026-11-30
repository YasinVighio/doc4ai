package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.util.Map;
import java.util.function.Supplier;

/** Resolves production database settings from environment variables, prompting only for missing ones. */
public class ProdDatabaseSettingsResolver {

    static final String VENDOR_KEY = "DB_VENDOR";
    static final String URL_KEY = "DB_URL";
    static final String NAME_KEY = "DB_NAME";
    static final String USER_KEY = "DB_USER";
    static final String PASSWORD_KEY = "DB_PWD";

    public DatabaseSettings resolve(Map<String, String> env, ConsoleInput in) {
        DatabaseVendor vendor = resolveVendor(env, in);
        String url = valueOf(env, URL_KEY);
        if (url == null) {
            url = prompt(URL_KEY, () -> in.readLine("Database server host:port (" + URL_KEY + "): "));
        }
        String serverAddress = normaliseServerAddress(url, URL_KEY, NAME_KEY);
        String name = valueOf(env, NAME_KEY);
        if (name == null) {
            name = promptNonBlank(NAME_KEY, "Database name (" + NAME_KEY + "): ", in);
        }
        String user = valueOf(env, USER_KEY);
        if (user == null) {
            user = prompt(USER_KEY, () -> in.readLine("Database user (" + USER_KEY + "): "));
        }
        String password = valueOf(env, PASSWORD_KEY);
        if (password == null) {
            password = prompt(PASSWORD_KEY,
                    () -> new String(in.readSecret("Database password (" + PASSWORD_KEY + "): ")));
        }
        return new DatabaseSettings(vendor, serverAddress, name.strip(), user, password);
    }

    /** Reduces the server address to {@code host:port}: tolerates a {@code jdbc:<vendor>://} prefix, rejects paths and spaces. */
    static String normaliseServerAddress(String value, String urlKey, String nameKey) {
        String address = value.strip();
        if (address.startsWith("jdbc:")) {
            int schemeEnd = address.indexOf("://");
            if (schemeEnd > 0) {
                address = address.substring(schemeEnd + 3);
            }
        }
        if (address.isEmpty() || address.contains("/") || address.contains("?")
                || address.chars().anyMatch(Character::isWhitespace)) {
            throw new BootstrapException(urlKey + " must be the server address as host:port only, "
                    + "without a database name, path or spaces; set the database name in " + nameKey);
        }
        return address;
    }

    /** Asks until a non-blank answer is given. */
    private static String promptNonBlank(String key, String question, ConsoleInput in) {
        while (true) {
            String answer = prompt(key, () -> in.readLine(question));
            if (answer != null && !answer.isBlank()) {
                return answer;
            }
        }
    }

    private static DatabaseVendor resolveVendor(Map<String, String> env, ConsoleInput in) {
        String value = valueOf(env, VENDOR_KEY);
        if (value != null) {
            try {
                return DatabaseVendor.fromValue(value);
            } catch (BootstrapException e) {
                throw new BootstrapException("Unsupported " + VENDOR_KEY + " value; use postgres or mysql");
            }
        }
        while (true) {
            String answer = prompt(VENDOR_KEY,
                    () -> in.readLine("Database vendor (" + VENDOR_KEY + "): 1. Postgres 2. MySQL: "));
            try {
                return DatabaseVendor.fromChoice(answer);
            } catch (BootstrapException e) {
                // invalid answer: ask again
            }
        }
    }

    /** Prompts for a missing value; without a usable console the failure names the variable to set. */
    private static String prompt(String key, Supplier<String> reader) {
        try {
            return reader.get();
        } catch (BootstrapException e) {
            throw new BootstrapException("Missing " + key + " and no console is available to ask for it; "
                    + "set the " + key + " environment variable");
        }
    }

    private static String valueOf(Map<String, String> env, String key) {
        String value = env.get(key);
        return value == null || value.isBlank() ? null : value;
    }
}
