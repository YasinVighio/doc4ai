package org.codekraken.doc4ai.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.codekraken.doc4ai.user.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class PostgresSchemaParityTests {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Test
    @DisplayName("OUT-17: Liquibase creates every application table on Postgres")
    void shouldCreateAllTables_whenLiquibaseRunsOnPostgres() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = current_schema()",
                String.class);

        assertThat(tables).contains(ExpectedSchema.TABLES);
    }

    @Test
    @DisplayName("OUT-17: application data operations work on Postgres")
    void shouldStoreAndAuthenticateUser_whenRunningOnPostgres() {
        userService.ensureSuperUser("pgadmin", "PgAdminPw1!");

        assertThat(authenticationManager.authenticate(UsernamePasswordAuthenticationToken
                .unauthenticated("pgadmin", "PgAdminPw1!")).isAuthenticated()).isTrue();
    }
}
