package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.codekraken.doc4ai.user.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProdBootstrapTests {

    private static final String SU = "root";
    private static final String SU_PASSWORD = "RootPassw0rd!";

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationManager authenticationManager;


    private static final String DB_PASSWORD = "DbSecretPwd#1";
    private static final Map<String, String> FULL_ENV = Map.of(
            "POSTGRES_DB_URL", "jdbc:postgresql://db/doc4ai",
            "POSTGRES_DB_USER", "app",
            "POSTGRES_DB_PWD", DB_PASSWORD);

    private final DatabaseConnectionValidator okValidator = settings -> { };

    @Test
    @DisplayName("OUT-6: super user is always prompted and created when absent")
    void shouldPromptAndCreateSuperUser_whenAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");

        DatabaseSettings settings = new ProdBootstrap(console, okValidator, userService).run(FULL_ENV);

        assertThat(settings).isEqualTo(new DatabaseSettings("jdbc:postgresql://db/doc4ai", "app", DB_PASSWORD));
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).hasSize(1);
        assertThat(userService.searchUsers("admin")).singleElement()
                .satisfies(u -> assertThat(u.superUser()).isTrue());
        assertThat(authenticate("admin", "AdminPassw0rd!").isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-6: super user is prompted even when all database variables are present")
    void shouldStillPromptSuperUser_whenDatabaseVariablesComplete() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");

        new ProdBootstrap(console, okValidator, userService).run(FULL_ENV);

        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).hasSize(1);
    }

    @Test
    @DisplayName("OUT-7: existing super user gets the new password; old one stops working")
    void shouldReplaceSuperUserPassword_whenSuperUserExists() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines(SU).withSecrets("ReplacedPassw0rd!");

        new ProdBootstrap(console, okValidator, userService).run(FULL_ENV);

        assertThat(authenticate(SU, "ReplacedPassw0rd!").isAuthenticated()).isTrue();
        assertThatThrownBy(() -> authenticate(SU, SU_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        assertThat(userService.searchUsers(SU)).hasSize(1);
    }

    @Test
    @DisplayName("OUT-5: failed connection aborts, prompts nothing further and creates no super user")
    void shouldAbortWithoutFurtherInit_whenConnectionFails(CapturedOutput output) {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        DatabaseConnectionValidator failing = settings -> {
            throw new BootstrapException("Cannot connect to PostgreSQL at " + settings.url() + ": check URL and credentials");
        };

        assertThatThrownBy(() -> new ProdBootstrap(console, failing, userService).run(FULL_ENV))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Cannot connect")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(DB_PASSWORD));

        assertThat(console.linePrompts).isEmpty();
        assertThat(console.secretPrompts).isEmpty();
        assertThat(userService.searchUsers("admin")).isEmpty();
        assertThat(output.getAll()).doesNotContain(DB_PASSWORD).doesNotContain("AdminPassw0rd!");
    }

    @Test
    @DisplayName("OUT-5: validator receives the resolved settings")
    void shouldValidateResolvedSettings_whenRunning() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        DatabaseSettings[] seen = new DatabaseSettings[1];

        new ProdBootstrap(console, s -> seen[0] = s, userService).run(FULL_ENV);

        assertThat(seen[0]).isEqualTo(new DatabaseSettings("jdbc:postgresql://db/doc4ai", "app", DB_PASSWORD));
    }

    @Test
    @DisplayName("OUT-8 / OUT-24: passwords typed at the prompt are not logged")
    void shouldNotLogPasswords_whenBootstrapRuns(CapturedOutput output) {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");

        new ProdBootstrap(console, okValidator, userService).run(FULL_ENV);

        assertThat(output.getAll()).doesNotContain("AdminPassw0rd!").doesNotContain(DB_PASSWORD);
    }

    private Authentication authenticate(String username, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }
}
