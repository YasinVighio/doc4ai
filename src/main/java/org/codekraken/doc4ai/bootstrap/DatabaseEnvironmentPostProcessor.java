package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

/**
 * Outside the {@code prod} profile: derives the datasource settings from {@code doc4ai.database.*} and creates the
 * database when absent (never recreating an existing one), unless {@code spring.datasource.url} is configured
 * directly or no {@code doc4ai.database.*} is set.
 */
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String VENDOR = "doc4ai.database.vendor";
    private static final String URL = "doc4ai.database.url";
    private static final String NAME = "doc4ai.database.name";
    private static final String USERNAME = "doc4ai.database.username";
    private static final String PASSWORD = "doc4ai.database.password";

    private final DatabaseProvisioner provisioner;

    public DatabaseEnvironmentPostProcessor() {
        this(new JdbcDatabaseProvisioner());
    }

    DatabaseEnvironmentPostProcessor(DatabaseProvisioner provisioner) {
        this.provisioner = provisioner;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (environment.acceptsProfiles(Profiles.of("prod")) || hasText(environment.getProperty("spring.datasource.url"))
                || !isConfigured(environment)) {
            return;
        }
        DatabaseSettings settings = new DatabaseSettings(vendor(environment), serverAddress(environment), name(environment),
                environment.getProperty(USERNAME, ""), environment.getProperty(PASSWORD, ""));
        provisioner.ensureDatabaseExists(settings);
        environment.getPropertySources().addFirst(new MapPropertySource("devDatabaseSettings", Map.of(
                "spring.datasource.url", settings.jdbcUrl(),
                "spring.datasource.driver-class-name", settings.vendor().driverClassName(),
                "spring.datasource.username", settings.user(),
                "spring.datasource.password", settings.password())));
    }

    private static boolean isConfigured(ConfigurableEnvironment environment) {
        for (String key : new String[] {VENDOR, URL, NAME, USERNAME, PASSWORD}) {
            if (hasText(environment.getProperty(key))) {
                return true;
            }
        }
        return false;
    }

    private static DatabaseVendor vendor(ConfigurableEnvironment environment) {
        String value = environment.getProperty(VENDOR);
        if (!hasText(value)) {
            throw new BootstrapException("Missing " + VENDOR + "; use postgres or mysql");
        }
        try {
            return DatabaseVendor.fromValue(value);
        } catch (BootstrapException e) {
            throw new BootstrapException("Unsupported " + VENDOR + " value; use postgres or mysql");
        }
    }

    private static String serverAddress(ConfigurableEnvironment environment) {
        String value = environment.getProperty(URL);
        if (!hasText(value)) {
            throw new BootstrapException("Missing " + URL + "; set the server address as host:port");
        }
        return ProdDatabaseSettingsResolver.normaliseServerAddress(value, URL, NAME);
    }

    private static String name(ConfigurableEnvironment environment) {
        String value = environment.getProperty(NAME);
        if (!hasText(value)) {
            throw new BootstrapException("Missing " + NAME + "; set the database name");
        }
        return value.strip();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
