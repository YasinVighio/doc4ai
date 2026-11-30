package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

/** Outside prod, doc4ai.database.* is turned into the datasource settings unless one is configured directly. */
class DatabaseEnvironmentPostProcessorTests {

    private static final String SECRET = "s3cr3t-pw";

    private final DatabaseEnvironmentPostProcessor processor = new DatabaseEnvironmentPostProcessor(settings -> { });

    private MockEnvironment devEnvironment(String vendor) {
        return new MockEnvironment()
                .withProperty("doc4ai.database.vendor", vendor)
                .withProperty("doc4ai.database.url", "localhost:3306")
                .withProperty("doc4ai.database.name", "doc4ai")
                .withProperty("doc4ai.database.username", "dev")
                .withProperty("doc4ai.database.password", SECRET);
    }

    private void process(MockEnvironment environment) {
        processor.postProcessEnvironment(environment, new SpringApplication());
    }

    @Test
    @DisplayName("OUT-23: mysql vendor derives a jdbc:mysql URL, credentials and driver")
    void shouldDeriveMysqlDatasource_whenVendorIsMysql() {
        MockEnvironment environment = devEnvironment("mysql");

        process(environment);

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:mysql://localhost:3306/doc4ai");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("dev");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo(SECRET);
        assertThat(environment.getProperty("spring.datasource.driver-class-name"))
                .isEqualTo("com.mysql.cj.jdbc.Driver");
    }

    @Test
    @DisplayName("OUT-23: postgres vendor derives a jdbc:postgresql URL and driver")
    void shouldDerivePostgresDatasource_whenVendorIsPostgres() {
        MockEnvironment environment = devEnvironment("postgres").withProperty("doc4ai.database.url", "db:5432");

        process(environment);

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://db:5432/doc4ai");
        assertThat(environment.getProperty("spring.datasource.driver-class-name")).isEqualTo("org.postgresql.Driver");
    }

    @Test
    @DisplayName("OUT-24: missing vendor fails naming doc4ai.database.vendor")
    void shouldFailNamingVendor_whenVendorMissing() {
        MockEnvironment environment = devEnvironment("mysql");
        environment.withProperty("doc4ai.database.vendor", "");

        assertThatThrownBy(() -> process(environment))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("doc4ai.database.vendor")
                .hasMessageNotContaining(SECRET);
    }

    @Test
    @DisplayName("OUT-24: vendor absent while other doc4ai.database.* are set fails naming doc4ai.database.vendor")
    void shouldFailNamingVendor_whenVendorAbsentButOthersSet() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("doc4ai.database.url", "localhost:3306")
                .withProperty("doc4ai.database.name", "doc4ai")
                .withProperty("doc4ai.database.password", SECRET);

        assertThatThrownBy(() -> process(environment))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("doc4ai.database.vendor")
                .hasMessageNotContaining(SECRET);
    }

    @Test
    @DisplayName("OUT-24: unsupported vendor fails naming doc4ai.database.vendor")
    void shouldFailNamingVendor_whenVendorUnsupported() {
        MockEnvironment environment = devEnvironment("oracle");

        assertThatThrownBy(() -> process(environment))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("doc4ai.database.vendor")
                .hasMessageNotContaining(SECRET);
    }

    @ParameterizedTest(name = "url \"{0}\"")
    @ValueSource(strings = {"localhost:3306/doc4ai", "local host:3306", "localhost:3306?x=1"})
    @DisplayName("OUT-24: malformed url fails naming doc4ai.database.url")
    void shouldFailNamingUrl_whenUrlMalformed(String url) {
        MockEnvironment environment = devEnvironment("mysql").withProperty("doc4ai.database.url", url);

        assertThatThrownBy(() -> process(environment))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("doc4ai.database.url")
                .hasMessageNotContaining(SECRET);
    }

    @Test
    @DisplayName("OUT-24: blank name fails naming doc4ai.database.name")
    void shouldFailNamingName_whenNameBlank() {
        MockEnvironment environment = devEnvironment("mysql").withProperty("doc4ai.database.name", "  ");

        assertThatThrownBy(() -> process(environment))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("doc4ai.database.name")
                .hasMessageNotContaining(SECRET);
    }

    @Test
    @DisplayName("OUT-25: without doc4ai.database.* the existing datasource settings stay untouched")
    void shouldLeaveDatasourceUntouched_whenNoDatabaseConfig() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:test")
                .withProperty("spring.datasource.username", "sa");

        process(environment);

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:h2:mem:test");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("sa");
        assertThat(environment.getProperty("spring.datasource.driver-class-name")).isNull();
    }

    @Test
    @DisplayName("OUT-25: without any datasource or doc4ai.database.* nothing is added")
    void shouldAddNothing_whenNoConfigAtAll() {
        MockEnvironment environment = new MockEnvironment();

        process(environment);

        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }

    @Test
    @DisplayName("OUT-25: an explicit spring.datasource.url wins over the derived one")
    void shouldKeepExplicitUrl_whenDatabaseConfigAlsoPresent() {
        MockEnvironment environment = devEnvironment("mysql")
                .withProperty("spring.datasource.url", "jdbc:h2:mem:test")
                .withProperty("spring.datasource.username", "sa");

        process(environment);

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:h2:mem:test");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("sa");
        assertThat(environment.getProperty("spring.datasource.driver-class-name")).isNull();
    }
}
