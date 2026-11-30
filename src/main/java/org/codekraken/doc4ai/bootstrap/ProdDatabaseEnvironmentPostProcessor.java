package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

/**
 * Before the context starts under the {@code prod} profile: resolves the database settings, proves the
 * connection works, creates the database if absent and hands the settings to the datasource. Failure aborts startup.
 */
public class ProdDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        DatabaseSettings settings = new ProdDatabaseSettingsResolver().resolve(System.getenv(),
                new StdConsoleInput());
        new JdbcDatabaseConnectionValidator().validate(settings);
        new JdbcDatabaseProvisioner().ensureDatabaseExists(settings);
        environment.getPropertySources().addFirst(new MapPropertySource("prodDatabaseSettings", Map.of(
                "spring.datasource.url", settings.jdbcUrl(),
                "spring.datasource.driver-class-name", settings.vendor().driverClassName(),
                "spring.datasource.username", settings.user(),
                "spring.datasource.password", settings.password())));
    }
}
