package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Duration;
import java.util.Map;

import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.codekraken.doc4ai.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProdBootstrapNoConsoleTests {

    private static final Duration NO_HANG = Duration.ofSeconds(10);
    private static final String DB_PASSWORD = "DbSecretPwd#1";

    @Autowired
    private UserService userService;

    private InputStream originalIn;

    @BeforeEach
    void closeStdin() {
        originalIn = System.in;
        System.setIn(new ByteArrayInputStream(new byte[0]));
    }

    @AfterEach
    void restoreStdin() {
        System.setIn(originalIn);
    }

    private ProdBootstrap bootstrapWithoutConsole() {
        return new ProdBootstrap(new StdConsoleInput(), settings -> { }, settings -> { }, userService);
    }

    @Test
    @DisplayName("OUT-16: missing vendor without a console fails fast and names DB_VENDOR")
    void shouldNameVendorVariable_whenNothingSetAndNoConsole() {
        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(Map.of())))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_VENDOR");
    }

    @Test
    @DisplayName("OUT-16: only the password missing without a console names DB_PWD")
    void shouldNamePasswordVariable_whenOnlyPasswordMissingAndNoConsole() {
        Map<String, String> env = Map.of(
                "DB_VENDOR", "postgres",
                "DB_URL", "db:3306",
                "DB_NAME", "doc4ai",
                "DB_USER", "app");

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_PWD");
    }

    @Test
    @DisplayName("OUT-21: only DB_NAME missing without a console names DB_NAME")
    void shouldNameDatabaseNameVariable_whenOnlyNameMissingAndNoConsole() {
        Map<String, String> env = Map.of(
                "DB_VENDOR", "postgres",
                "DB_URL", "db:5432",
                "DB_USER", "app",
                "DB_PWD", DB_PASSWORD);

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_NAME");
    }

    @Test
    @DisplayName("OUT-16: missing Super User input without a console fails with a message naming the Super User")
    void shouldFailWithClearMessage_whenSuperUserCannotBePromptedAndNoConsole() {
        Map<String, String> env = Map.of(
                "DB_VENDOR", "mysql",
                "DB_URL", "db:3306",
                "DB_NAME", "doc4ai",
                "DB_USER", "app",
                "DB_PWD", DB_PASSWORD);

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Super User")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(DB_PASSWORD));
    }

    @Test
    @DisplayName("OUT-16: reset question without a console fails clearly and leaves the existing Super User intact")
    void shouldFailAndKeepSuperUser_whenResetQuestionCannotBeAsked() {
        userService.ensureSuperUser("root", "RootPassw0rd!");
        Map<String, String> env = Map.of(
                "DB_VENDOR", "mysql",
                "DB_URL", "db:3306",
                "DB_NAME", "doc4ai",
                "DB_USER", "app",
                "DB_PWD", DB_PASSWORD);

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Super User");

        assertThat(userService.searchUsers("root")).hasSize(1);
        assertThat(userService.superUserExists()).isTrue();
    }

    @Test
    @DisplayName("OUT-16: a failed bootstrap creates no Super User")
    void shouldCreateNoSuperUser_whenBootstrapFailsWithoutConsole() {
        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(Map.of())))
                .isInstanceOf(BootstrapException.class);

        assertThat(userService.searchUsers("admin")).isEmpty();
    }
}
