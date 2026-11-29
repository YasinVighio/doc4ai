package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProdDatabaseSettingsResolverTests {

    private final ProdDatabaseSettingsResolver resolver = new ProdDatabaseSettingsResolver();

    @Test
    @DisplayName("OUT-4: nothing is prompted when all variables are present")
    void shouldNotPrompt_whenAllVariablesPresent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput();
        Map<String, String> env = Map.of(
                "POSTGRES_DB_URL", "jdbc:postgresql://db/doc4ai",
                "POSTGRES_DB_USER", "app",
                "POSTGRES_DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings("jdbc:postgresql://db/doc4ai", "app", "s3cretPwd!"));
        assertThat(console.linePrompts).isEmpty();
        assertThat(console.secretPrompts).isEmpty();
    }

    @Test
    @DisplayName("OUT-4: only the missing user and password are requested")
    void shouldPromptOnlyForMissing_whenUserAndPasswordAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("typedUser").withSecrets("typedPwd");
        Map<String, String> env = Map.of("POSTGRES_DB_URL", "jdbc:postgresql://db/doc4ai");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings("jdbc:postgresql://db/doc4ai", "typedUser", "typedPwd"));
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).hasSize(1);
    }

    @Test
    @DisplayName("OUT-4: only the missing URL is requested")
    void shouldPromptOnlyForUrl_whenUrlAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("jdbc:postgresql://typed/db");
        Map<String, String> env = Map.of("POSTGRES_DB_USER", "app", "POSTGRES_DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings("jdbc:postgresql://typed/db", "app", "s3cretPwd!"));
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).isEmpty();
    }

    @Test
    @DisplayName("OUT-4: blank variables are treated as missing")
    void shouldPrompt_whenVariablesBlank() {
        ScriptedConsoleInput console = new ScriptedConsoleInput()
                .withLines("jdbc:postgresql://typed/db", "typedUser").withSecrets("typedPwd");
        Map<String, String> env = Map.of("POSTGRES_DB_URL", "  ", "POSTGRES_DB_USER", "", "POSTGRES_DB_PWD", " ");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings("jdbc:postgresql://typed/db", "typedUser", "typedPwd"));
        assertThat(console.linePrompts).hasSize(2);
        assertThat(console.secretPrompts).hasSize(1);
    }
}
