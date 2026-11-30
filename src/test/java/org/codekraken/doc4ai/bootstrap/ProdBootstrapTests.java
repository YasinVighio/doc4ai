package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.codekraken.doc4ai.user.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
    private static final String DB_PASSWORD = "DbSecretPwd#1";
    private static final Map<String, String> FULL_ENV = Map.of(
            "DB_VENDOR", "mysql",
            "DB_URL", "db:3306",
            "DB_NAME", "doc4ai",
            "DB_USER", "app",
            "DB_PWD", DB_PASSWORD);
    private static final DatabaseSettings EXPECTED_SETTINGS =
            new DatabaseSettings(DatabaseVendor.MYSQL, "db:3306", "doc4ai", "app", DB_PASSWORD);

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationManager authenticationManager;

    private final List<String> events = new ArrayList<>();
    private final DatabaseConnectionValidator okValidator = s -> events.add("validate");
    private final DatabaseProvisioner okProvisioner = s -> events.add("provision");

    private ProdBootstrap bootstrap(ScriptedConsoleInput console) {
        return new ProdBootstrap(console, okValidator, okProvisioner, userService);
    }

    @Test
    @DisplayName("OUT-11: when no Super User exists the operator is asked for username and password and it is created")
    void shouldPromptAndCreateSuperUser_whenAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");

        DatabaseSettings settings = bootstrap(console).run(FULL_ENV);

        assertThat(settings).isEqualTo(EXPECTED_SETTINGS);
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).hasSize(1);
        assertThat(userService.searchUsers("admin")).singleElement()
                .satisfies(u -> assertThat(u.superUser()).isTrue());
        assertThat(authenticate("admin", "AdminPassw0rd!").isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-11: blank Super User username and password are asked again")
    void shouldAskAgain_whenSuperUserInputBlank() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("", "   ", "admin")
                .withSecrets("", "AdminPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(console.linePrompts).hasSize(3);
        assertThat(console.secretPrompts).hasSize(2);
        assertThat(authenticate("admin", "AdminPassw0rd!").isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-12: when a Super User exists the operator is asked whether to reset it")
    void shouldAskToReset_whenSuperUserExists() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("n");

        bootstrap(console).run(FULL_ENV);

        assertThat(console.linePrompts).singleElement()
                .satisfies(prompt -> assertThat(prompt.toLowerCase()).contains("reset"));
        assertThat(console.secretPrompts).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"y", "yes", "Y", "YES", "Yes"})
    @DisplayName("OUT-13: answering yes replaces the Super User username and password")
    void shouldReplaceSuperUserCredentials_whenResetAnsweredYes(String answer) {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines(answer, "newadmin")
                .withSecrets("ReplacedPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(authenticate("newadmin", "ReplacedPassw0rd!").isAuthenticated()).isTrue();
        assertThatThrownBy(() -> authenticate(SU, SU_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        assertThat(userService.searchUsers(SU)).isEmpty();
        assertThat(userService.searchUsers("newadmin")).singleElement()
                .satisfies(u -> assertThat(u.superUser()).isTrue());
    }

    @Test
    @DisplayName("OUT-13: reset with the same username only changes the password and keeps one Super User")
    void shouldKeepOneSuperUser_whenResetKeepsUsername() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("yes", SU)
                .withSecrets("ReplacedPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(authenticate(SU, "ReplacedPassw0rd!").isAuthenticated()).isTrue();
        assertThatThrownBy(() -> authenticate(SU, SU_PASSWORD)).isInstanceOf(BadCredentialsException.class);
        assertThat(userService.searchUsers(SU)).hasSize(1);
    }

    @Test
    @DisplayName("OUT-15: blank new credentials during reset are asked again")
    void shouldAskAgain_whenResetCredentialsBlank() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("y", " ", "newadmin")
                .withSecrets("", "ReplacedPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(console.linePrompts).hasSize(3);
        assertThat(console.secretPrompts).hasSize(2);
        assertThat(authenticate("newadmin", "ReplacedPassw0rd!").isAuthenticated()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"n", "no", "N", "NO"})
    @DisplayName("OUT-14: answering no keeps the Super User and asks for no credentials")
    void shouldLeaveSuperUserUnchanged_whenResetAnsweredNo(String answer) {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines(answer);

        bootstrap(console).run(FULL_ENV);

        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).isEmpty();
        assertThat(authenticate(SU, SU_PASSWORD).isAuthenticated()).isTrue();
        assertThat(userService.searchUsers(SU)).hasSize(1);
    }

    @Test
    @DisplayName("OUT-12: an answer other than yes or no asks the reset question again")
    void shouldAskAgain_whenResetAnswerUnrecognised() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("maybe", "", "no");

        bootstrap(console).run(FULL_ENV);

        assertThat(console.linePrompts).hasSize(3);
        assertThat(authenticate(SU, SU_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-7/8: connection is validated first, then the database ensured, then the Super User asked")
    void shouldRunStepsInOrder_whenBootstrapRuns() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        DatabaseConnectionValidator validator = s -> events.add("validate");
        DatabaseProvisioner provisioner = s -> events.add("provision");
        ConsoleInput recordingConsole = new ConsoleInput() {
            @Override
            public String readLine(String prompt) {
                events.add("prompt");
                return console.readLine(prompt);
            }

            @Override
            public char[] readSecret(String prompt) {
                return console.readSecret(prompt);
            }
        };

        new ProdBootstrap(recordingConsole, validator, provisioner, userService).run(FULL_ENV);

        assertThat(events).containsExactly("validate", "provision", "prompt");
    }

    @Test
    @DisplayName("OUT-7: validator and provisioner receive the resolved settings")
    void shouldPassResolvedSettings_whenRunning() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        List<DatabaseSettings> validated = new ArrayList<>();
        List<DatabaseSettings> provisioned = new ArrayList<>();

        new ProdBootstrap(console, validated::add, provisioned::add, userService).run(FULL_ENV);

        assertThat(validated).containsExactly(EXPECTED_SETTINGS);
        assertThat(provisioned).containsExactly(EXPECTED_SETTINGS);
    }

    @Test
    @DisplayName("OUT-19: validator and provisioner receive settings whose JDBC URL targets the server and database")
    void shouldPassJdbcUrl_whenRunning() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        List<DatabaseSettings> validated = new ArrayList<>();

        new ProdBootstrap(console, validated::add, s -> { }, userService).run(FULL_ENV);

        assertThat(validated).singleElement()
                .satisfies(s -> assertThat(s.jdbcUrl()).isEqualTo("jdbc:mysql://db:3306/doc4ai"));
    }

    @Test
    @DisplayName("OUT-20: a missing DB_NAME is prompted by the bootstrap and passed on")
    void shouldPromptDatabaseName_whenDbNameMissing() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("typed_db", "admin")
                .withSecrets("AdminPassw0rd!");
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", "db:3306", "DB_USER", "app",
                "DB_PWD", DB_PASSWORD);
        List<DatabaseSettings> provisioned = new ArrayList<>();

        new ProdBootstrap(console, s -> { }, provisioned::add, userService).run(env);

        assertThat(provisioned).singleElement().satisfies(s -> assertThat(s.databaseName()).isEqualTo("typed_db"));
    }

    @Test
    @DisplayName("OUT-22: a DB_URL with a database path aborts before connecting, creating or asking anything")
    void shouldAbortBeforeConnecting_whenServerAddressMalformed() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", "db:3306/doc4ai", "DB_NAME", "doc4ai",
                "DB_USER", "app", "DB_PWD", DB_PASSWORD);

        assertThatThrownBy(() -> bootstrap(console).run(env))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_URL");

        assertThat(events).isEmpty();
        assertThat(console.linePrompts).isEmpty();
    }

    @Test
    @DisplayName("OUT-6: failed connection aborts before creating the database or asking anything else")
    void shouldAbortWithoutFurtherInit_whenConnectionFails(CapturedOutput output) {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        DatabaseConnectionValidator failing = s -> {
            throw new BootstrapException("Cannot connect to the database: check DB_URL, DB_NAME, DB_USER and DB_PWD");
        };

        assertThatThrownBy(() -> new ProdBootstrap(console, failing, okProvisioner, userService).run(FULL_ENV))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Cannot connect")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(DB_PASSWORD));

        assertThat(events).doesNotContain("provision");
        assertThat(console.linePrompts).isEmpty();
        assertThat(console.secretPrompts).isEmpty();
        assertThat(userService.searchUsers("admin")).isEmpty();
        assertThat(output.getAll()).doesNotContain(DB_PASSWORD).doesNotContain("AdminPassw0rd!");
    }

    @Test
    @DisplayName("OUT-9: failed database creation aborts before the Super User is asked or created")
    void shouldAbortWithoutSuperUser_whenProvisioningFails() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");
        DatabaseProvisioner failing = s -> {
            throw new BootstrapException("Cannot create database doc4ai: the user lacks the privilege");
        };

        assertThatThrownBy(() -> new ProdBootstrap(console, okValidator, failing, userService).run(FULL_ENV))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Cannot create database");

        assertThat(console.linePrompts).isEmpty();
        assertThat(userService.searchUsers("admin")).isEmpty();
    }

    @Test
    @DisplayName("OUT-15: passwords typed at the prompts are not printed or logged")
    void shouldNotLogPasswords_whenBootstrapRuns(CapturedOutput output) {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("admin").withSecrets("AdminPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(output.getAll()).doesNotContain("AdminPassw0rd!").doesNotContain(DB_PASSWORD);
    }

    @Test
    @DisplayName("OUT-15: reset passwords are not printed or logged")
    void shouldNotLogPasswords_whenSuperUserReset(CapturedOutput output) {
        userService.ensureSuperUser(SU, SU_PASSWORD);
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("y", "newadmin")
                .withSecrets("ReplacedPassw0rd!");

        bootstrap(console).run(FULL_ENV);

        assertThat(output.getAll()).doesNotContain("ReplacedPassw0rd!").doesNotContain(SU_PASSWORD)
                .doesNotContain(DB_PASSWORD);
    }

    private Authentication authenticate(String username, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }
}
