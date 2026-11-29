package org.codekraken.doc4ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ConfigurationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("OUT-1: dev is the default profile when none is configured")
    void shouldDefaultToDevProfile_whenNoProfileConfigured() {
        assertThat(environment.getProperty("spring.profiles.default")).isEqualTo("dev");
        assertThat(environment.getDefaultProfiles()).contains("dev");
    }

    @Test
    @DisplayName("OUT-9: Liquibase applied changelogs on startup")
    void shouldApplyChangelogs_whenAppStarts() {
        Integer applied = jdbc.queryForObject("select count(*) from DATABASECHANGELOG", Integer.class);

        assertThat(applied).isPositive();
    }

    @Test
    @DisplayName("OUT-9: schema exists after migrations")
    void shouldHaveSchema_whenMigrationsApplied() {
        Integer users = jdbc.queryForObject("select count(*) from app_user", Integer.class);

        assertThat(users).isNotNegative();
    }

    @Test
    @DisplayName("OUT-9: JPA does not generate the schema")
    void shouldNotGenerateSchema_whenJpaConfigured() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isIn("none", "validate");
    }
}
