package org.codekraken.doc4ai.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.dto.DatabaseVendor;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DatabaseVendorTests {

    @ParameterizedTest
    @CsvSource({"postgres,POSTGRES", "POSTGRES,POSTGRES", "mysql,MYSQL", "MySQL,MYSQL"})
    @DisplayName("OUT-3: DB_VENDOR values postgres and mysql are accepted in any letter case")
    void shouldParseVendor_whenValueIsSupported(String value, DatabaseVendor expected) {
        assertThat(DatabaseVendor.fromValue(value)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"oracle", "", "postgresql2", "mariadb"})
    @DisplayName("OUT-5: an unsupported DB_VENDOR value is rejected")
    void shouldRejectVendor_whenValueIsUnsupported(String value) {
        assertThatThrownBy(() -> DatabaseVendor.fromValue(value)).isInstanceOf(BootstrapException.class);
    }

    @Test
    @DisplayName("OUT-4: prompt choice 1 is Postgres and 2 is MySQL")
    void shouldMapChoices_whenOneOrTwo() {
        assertThat(DatabaseVendor.fromChoice("1")).isEqualTo(DatabaseVendor.POSTGRES);
        assertThat(DatabaseVendor.fromChoice("2")).isEqualTo(DatabaseVendor.MYSQL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "3", "", "postgres", "x"})
    @DisplayName("OUT-5: any other prompt choice is rejected")
    void shouldRejectChoice_whenNotOneOrTwo(String choice) {
        assertThatThrownBy(() -> DatabaseVendor.fromChoice(choice)).isInstanceOf(BootstrapException.class);
    }

    @Test
    @DisplayName("OUT-15: database settings never print the password")
    void shouldHidePassword_whenSettingsPrinted() {
        DatabaseSettings settings = new DatabaseSettings(DatabaseVendor.MYSQL, "db:3306", "doc4ai", "app",
                "DbSecretPwd#1");

        assertThat(settings.toString()).doesNotContain("DbSecretPwd#1").contains("app");
    }
}
