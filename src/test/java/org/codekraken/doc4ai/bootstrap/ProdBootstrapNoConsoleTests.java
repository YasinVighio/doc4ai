package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
        return new ProdBootstrap(new StdConsoleInput(), settings -> { }, userService);
    }

    @Test
    @DisplayName("P4-12: missing database values without a console fail fast and name the missing variable")
    void shouldFailWithClearMessage_whenDatabaseValuesMissingAndNoConsole() {
        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(Map.of())))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("POSTGRES_DB_URL");
    }

    @Test
    @DisplayName("P4-12: only the password missing without a console names that variable and leaks no value")
    void shouldNamePasswordVariable_whenOnlyPasswordMissingAndNoConsole() {
        Map<String, String> env = Map.of(
                "POSTGRES_DB_URL", "jdbc:postgresql://db/doc4ai",
                "POSTGRES_DB_USER", "app");

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("POSTGRES_DB_PWD");
    }

    @Test
    @DisplayName("P4-12: missing Super User input without a console fails with a message naming the Super User")
    void shouldFailWithClearMessage_whenSuperUserCannotBePromptedAndNoConsole() {
        Map<String, String> env = Map.of(
                "POSTGRES_DB_URL", "jdbc:postgresql://db/doc4ai",
                "POSTGRES_DB_USER", "app",
                "POSTGRES_DB_PWD", DB_PASSWORD);

        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(env)))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("Super User")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(DB_PASSWORD));
    }

    @Test
    @DisplayName("P4-12: a failed bootstrap creates no Super User")
    void shouldCreateNoSuperUser_whenBootstrapFailsWithoutConsole() {
        assertThatThrownBy(() -> assertTimeoutPreemptively(NO_HANG, () -> bootstrapWithoutConsole().run(Map.of())))
                .isInstanceOf(BootstrapException.class);

        assertThat(userService.searchUsers("admin")).isEmpty();
    }
}
