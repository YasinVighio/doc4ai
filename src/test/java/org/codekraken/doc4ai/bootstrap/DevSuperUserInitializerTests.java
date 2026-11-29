package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
        "doc4ai.superuser.username=devadmin",
        "doc4ai.superuser.password=DevAdminPassw0rd!"})
@ActiveProfiles("test")
class DevSuperUserInitializerTests {

    @Autowired
    private DevSuperUserInitializer initializer;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("OUT-2: configured super user exists after startup and can authenticate")
    void shouldCreateSuperUser_whenAppStartsWithDevConfig() {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("devadmin", "DevAdminPassw0rd!"));

        assertThat(authentication.isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-3: running the dev bootstrap again does not create a second super user")
    void shouldNotDuplicateSuperUser_whenBootstrapRunsAgain() throws Exception {
        initializer.run(new DefaultApplicationArguments());
        initializer.run(new DefaultApplicationArguments());

        Integer count = jdbc.queryForObject(
                "select count(*) from app_user where lower(username) = 'devadmin'", Integer.class);
        assertThat(count).isEqualTo(1);
    }
}
