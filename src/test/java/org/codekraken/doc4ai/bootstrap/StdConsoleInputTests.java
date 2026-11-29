package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class StdConsoleInputTests {

    private InputStream originalIn;

    @BeforeEach
    void rememberStdin() {
        originalIn = System.in;
    }

    @AfterEach
    void restoreStdin() {
        System.setIn(originalIn);
    }

    @Test
    @DisplayName("OUT-8: with no system console the secret is read from the fallback reader without echo")
    void shouldReadSecretFromFallback_whenNoConsole(CapturedOutput output) {
        System.setIn(new ByteArrayInputStream("TopSecretPw1!\n".getBytes(StandardCharsets.UTF_8)));
        StdConsoleInput input = new StdConsoleInput();

        char[] secret = input.readSecret("Password: ");

        assertThat(new String(secret)).isEqualTo("TopSecretPw1!");
        assertThat(output.getAll()).doesNotContain("TopSecretPw1!");
    }

    @Test
    @DisplayName("OUT-8: with no system console a line is read from the fallback reader")
    void shouldReadLineFromFallback_whenNoConsole() {
        System.setIn(new ByteArrayInputStream("admin\n".getBytes(StandardCharsets.UTF_8)));
        StdConsoleInput input = new StdConsoleInput();

        String line = input.readLine("Username: ");

        assertThat(line).isEqualTo("admin");
    }

    @Test
    @DisplayName("OUT-8: prompts are written to the output so the operator sees them")
    void shouldShowPrompt_whenReading() {
        System.setIn(new ByteArrayInputStream("admin\n".getBytes(StandardCharsets.UTF_8)));
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            new StdConsoleInput().readLine("Super User name: ");
        } finally {
            System.setOut(originalOut);
        }

        assertThat(captured.toString(StandardCharsets.UTF_8)).contains("Super User name:");
    }
}
