package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProdDatabaseSettingsResolverTests {

    private static final String SERVER = "localhost:1234";
    private static final String NAME = "test_db_doc4ai";

    private final ProdDatabaseSettingsResolver resolver = new ProdDatabaseSettingsResolver();

    @ParameterizedTest
    @CsvSource({"postgres,POSTGRES", "mysql,MYSQL", "MySQL,MYSQL"})
    @DisplayName("OUT-3: DB_VENDOR selects the vendor and nothing is prompted")
    void shouldUseVendorFromEnv_whenAllVariablesPresent(String vendor, DatabaseVendor expected) {
        ScriptedConsoleInput console = new ScriptedConsoleInput();
        Map<String, String> env = Map.of("DB_VENDOR", vendor, "DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app",
                "DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings(expected, SERVER, NAME, "app", "s3cretPwd!"));
        assertThat(console.linePrompts).isEmpty();
        assertThat(console.secretPrompts).isEmpty();
    }

    @Test
    @DisplayName("OUT-4: vendor is asked as '1. Postgres 2. MySQL' and choice 2 selects MySQL")
    void shouldPromptVendor_whenDbVendorUnset() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("2");
        Map<String, String> env = Map.of("DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings.vendor()).isEqualTo(DatabaseVendor.MYSQL);
        assertThat(console.linePrompts).singleElement().satisfies(prompt -> assertThat(prompt)
                .contains("1").contains("Postgres").contains("2").contains("MySQL"));
    }

    @Test
    @DisplayName("OUT-4: choice 1 selects Postgres")
    void shouldSelectPostgres_whenChoiceIsOne() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("1");
        Map<String, String> env = Map.of("DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings(DatabaseVendor.POSTGRES, SERVER, NAME, "app", "s3cretPwd!"));
    }

    @Test
    @DisplayName("OUT-4: blank DB_VENDOR is treated as unset")
    void shouldPromptVendor_whenDbVendorBlank() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("1");
        Map<String, String> env = Map.of("DB_VENDOR", "  ", "DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "p");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings.vendor()).isEqualTo(DatabaseVendor.POSTGRES);
        assertThat(console.linePrompts).hasSize(1);
    }

    @Test
    @DisplayName("OUT-5: an unsupported DB_VENDOR fails with a message naming the variable and the options")
    void shouldFail_whenDbVendorUnsupported() {
        ScriptedConsoleInput console = new ScriptedConsoleInput();
        Map<String, String> env = Map.of("DB_VENDOR", "oracle", "DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "p");

        assertThatThrownBy(() -> resolver.resolve(env, console))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_VENDOR")
                .hasMessageContaining("postgres")
                .hasMessageContaining("mysql");
    }

    @Test
    @DisplayName("OUT-5: an invalid prompt answer asks the vendor again")
    void shouldReprompt_whenVendorAnswerInvalid() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("9", "oracle", "2");
        Map<String, String> env = Map.of("DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings.vendor()).isEqualTo(DatabaseVendor.MYSQL);
        assertThat(console.linePrompts).hasSize(3);
    }

    @Test
    @DisplayName("OUT-4: only the missing user and password are requested")
    void shouldPromptOnlyForMissing_whenUserAndPasswordAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("typedUser").withSecrets("typedPwd");
        Map<String, String> env = Map.of("DB_VENDOR", "postgres", "DB_URL", SERVER, "DB_NAME", NAME);

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings)
                .isEqualTo(new DatabaseSettings(DatabaseVendor.POSTGRES, SERVER, NAME, "typedUser", "typedPwd"));
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).hasSize(1);
    }

    @Test
    @DisplayName("OUT-4: only the missing server address is requested")
    void shouldPromptOnlyForUrl_whenUrlAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("typed-host:3306");
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_NAME", NAME, "DB_USER", "app",
                "DB_PWD", "s3cretPwd!");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(
                new DatabaseSettings(DatabaseVendor.MYSQL, "typed-host:3306", NAME, "app", "s3cretPwd!"));
        assertThat(console.linePrompts).hasSize(1);
        assertThat(console.secretPrompts).isEmpty();
    }

    @Test
    @DisplayName("OUT-4/20: blank variables are treated as missing and asked in order vendor, URL, DB name, user, password")
    void shouldPromptInOrder_whenAllVariablesBlank() {
        ScriptedConsoleInput console = new ScriptedConsoleInput()
                .withLines("1", "typed-host:5432", "typed_db", "typedUser").withSecrets("typedPwd");
        Map<String, String> env = Map.of("DB_VENDOR", " ", "DB_URL", "  ", "DB_NAME", "", "DB_USER", "",
                "DB_PWD", " ");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings(DatabaseVendor.POSTGRES, "typed-host:5432", "typed_db",
                "typedUser", "typedPwd"));
        assertThat(console.linePrompts).hasSize(4);
        assertThat(console.linePrompts.get(0)).contains("Postgres");
        assertThat(console.linePrompts.get(1)).contains("DB_URL");
        assertThat(console.linePrompts.get(2)).contains("DB_NAME");
        assertThat(console.secretPrompts).hasSize(1);
    }

    @Test
    @DisplayName("OUT-20: a missing DB_NAME is asked separately and the answer is used")
    void shouldPromptDatabaseName_whenDbNameAbsent() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("typed_db");
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", SERVER, "DB_USER", "app", "DB_PWD", "p");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings).isEqualTo(new DatabaseSettings(DatabaseVendor.MYSQL, SERVER, "typed_db", "app", "p"));
        assertThat(console.linePrompts).singleElement().satisfies(prompt -> assertThat(prompt).contains("DB_NAME"));
    }

    @Test
    @DisplayName("OUT-20: a blank DB name answer is asked again")
    void shouldAskDatabaseNameAgain_whenAnswerBlank() {
        ScriptedConsoleInput console = new ScriptedConsoleInput().withLines("", "   ", "typed_db");
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", SERVER, "DB_USER", "app", "DB_PWD", "p");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings.databaseName()).isEqualTo("typed_db");
        assertThat(console.linePrompts).hasSize(3);
    }

    @ParameterizedTest
    @CsvSource({"jdbc:mysql://localhost:1234,localhost:1234", "jdbc:postgresql://db.example:5432,db.example:5432",
            "localhost:1234,localhost:1234"})
    @DisplayName("OUT-19: an optional jdbc:<vendor>:// prefix on DB_URL is stripped to host:port")
    void shouldNormaliseServerAddress_whenPrefixPresent(String dbUrl, String expected) {
        ScriptedConsoleInput console = new ScriptedConsoleInput();
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", dbUrl, "DB_NAME", NAME, "DB_USER", "app",
                "DB_PWD", "p");

        DatabaseSettings settings = resolver.resolve(env, console);

        assertThat(settings.serverAddress()).isEqualTo(expected);
        assertThat(console.linePrompts).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost:1234/doc4ai", "jdbc:mysql://localhost:1234/doc4ai", "local host:1234",
            "localhost: 1234 "})
    @DisplayName("OUT-22: a DB_URL with a database path or spaces fails with a message naming DB_URL")
    void shouldFail_whenServerAddressMalformed(String dbUrl) {
        ScriptedConsoleInput console = new ScriptedConsoleInput();
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", dbUrl, "DB_NAME", NAME, "DB_USER", "app",
                "DB_PWD", "p");

        assertThatThrownBy(() -> resolver.resolve(env, console))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_URL");
    }

    @Test
    @DisplayName("OUT-16: missing DB_VENDOR without a console names DB_VENDOR")
    void shouldNameVendorVariable_whenNoConsoleAndVendorMissing() {
        ConsoleInput noConsole = new NoConsole();
        Map<String, String> env = Map.of("DB_URL", SERVER, "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "p");

        assertThatThrownBy(() -> resolver.resolve(env, noConsole))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_VENDOR");
    }

    @Test
    @DisplayName("OUT-16: missing DB_URL without a console names DB_URL")
    void shouldNameUrlVariable_whenNoConsoleAndUrlMissing() {
        ConsoleInput noConsole = new NoConsole();
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_NAME", NAME, "DB_USER", "app", "DB_PWD", "p");

        assertThatThrownBy(() -> resolver.resolve(env, noConsole))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_URL");
    }

    @Test
    @DisplayName("OUT-21: missing DB_NAME without a console names DB_NAME")
    void shouldNameDatabaseNameVariable_whenNoConsoleAndNameMissing() {
        ConsoleInput noConsole = new NoConsole();
        Map<String, String> env = Map.of("DB_VENDOR", "mysql", "DB_URL", SERVER, "DB_USER", "app", "DB_PWD", "p");

        assertThatThrownBy(() -> resolver.resolve(env, noConsole))
                .isInstanceOf(BootstrapException.class)
                .hasMessageContaining("DB_NAME");
    }

    /** A console that is not available: every read fails like {@link StdConsoleInput} does. */
    private static final class NoConsole implements ConsoleInput {

        @Override
        public String readLine(String prompt) {
            throw new BootstrapException("no console");
        }

        @Override
        public char[] readSecret(String prompt) {
            throw new BootstrapException("no console");
        }
    }
}
