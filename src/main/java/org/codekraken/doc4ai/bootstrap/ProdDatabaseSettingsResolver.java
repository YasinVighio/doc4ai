package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;

import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.util.Map;
import java.util.function.Supplier;

/** Resolves production database settings from environment variables, prompting only for missing ones. */
public class ProdDatabaseSettingsResolver {

    static final String URL_KEY = "POSTGRES_DB_URL";
    static final String USER_KEY = "POSTGRES_DB_USER";
    static final String PASSWORD_KEY = "POSTGRES_DB_PWD";

    public ProdDatabaseSettingsResolver() {
    }

    public DatabaseSettings resolve(Map<String, String> env, ConsoleInput in) {
        String url = valueOf(env, URL_KEY);
        if (url == null) {
            url = prompt(URL_KEY, () -> in.readLine("PostgreSQL database URL (" + URL_KEY + "): "));
        }
        String user = valueOf(env, USER_KEY);
        if (user == null) {
            user = prompt(USER_KEY, () -> in.readLine("PostgreSQL database user (" + USER_KEY + "): "));
        }
        String password = valueOf(env, PASSWORD_KEY);
        if (password == null) {
            password = prompt(PASSWORD_KEY,
                    () -> new String(in.readSecret("PostgreSQL database password (" + PASSWORD_KEY + "): ")));
        }
        return new DatabaseSettings(url, user, password);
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
