package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** Reads the shipped dev configuration: the vendor property decides which database dev uses. */
class DevDatabaseVendorConfigTests {

    private PropertySource<?> devConfig() throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("dev", new ClassPathResource("application-dev.yml"));
        return sources.getFirst();
    }

    @Test
    @DisplayName("OUT-1: dev configuration declares the vendor as postgres or mysql")
    void shouldDeclareSupportedVendor_whenDevConfigLoaded() throws IOException {
        PropertySource<?> dev = devConfig();
        Object vendor = dev.getProperty("doc4ai.database.vendor");
        if ("${db.active}".equals(vendor)) {
            vendor = dev.getProperty("db.active");
        }

        assertThat(vendor).isNotNull();
        assertThat(vendor.toString().toLowerCase()).isIn("postgres", "mysql");
    }

    @Test
    @DisplayName("OUT-23: dev yml declares vendor, url, name, username and password")
    void shouldDeclareDatabaseSettings_whenDevConfigLoaded() throws IOException {
        PropertySource<?> dev = devConfig();

        assertThat(dev.getProperty("doc4ai.database.vendor")).isNotNull();
        assertThat(dev.getProperty("doc4ai.database.url")).isNotNull();
        assertThat(dev.getProperty("doc4ai.database.name")).isNotNull();
        assertThat(dev.getProperty("doc4ai.database.username")).isNotNull();
        assertThat(dev.getProperty("doc4ai.database.password")).isNotNull();
    }

    @Test
    @DisplayName("OUT-23: dev yml does not hand-write any spring.datasource.* property")
    void shouldNotDeclareDatasourceUrl_whenDevConfigLoaded() throws IOException {
        PropertySource<?> dev = devConfig();

        assertThat(dev.getProperty("spring.datasource.url")).isNull();
        assertThat(dev.getProperty("spring.datasource.username")).isNull();
        assertThat(dev.getProperty("spring.datasource.password")).isNull();
    }

    @Test
    @DisplayName("OUT-18: dev Super User credentials are still configured in the dev yml")
    void shouldKeepDevSuperUserCredentials_whenDevConfigLoaded() throws IOException {
        PropertySource<?> dev = devConfig();

        assertThat(dev.getProperty("doc4ai.superuser.username")).isEqualTo("admin");
        assertThat(dev.getProperty("doc4ai.superuser.password")).isNotNull();
    }
}
