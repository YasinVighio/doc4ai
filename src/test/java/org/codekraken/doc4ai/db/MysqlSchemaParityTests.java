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
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class MysqlSchemaParityTests {

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Test
    @DisplayName("OUT-17: Liquibase creates every application table on MySQL")
    void shouldCreateAllTables_whenLiquibaseRunsOnMysql() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = database()", String.class)
                .stream().map(String::toLowerCase).toList();

        assertThat(tables).contains(ExpectedSchema.TABLES);
    }

    @Test
    @DisplayName("OUT-17: application data operations work on MySQL")
    void shouldStoreAndAuthenticateUser_whenRunningOnMysql() {
        userService.ensureSuperUser("mysqladmin", "MysqlAdminPw1!");

        assertThat(authenticationManager.authenticate(UsernamePasswordAuthenticationToken
                .unauthenticated("mysqladmin", "MysqlAdminPw1!")).isAuthenticated()).isTrue();
    }
}
