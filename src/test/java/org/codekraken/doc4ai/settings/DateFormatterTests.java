package org.codekraken.doc4ai.settings;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DateFormatterTests extends Phase3TestSupport {

    private static final Instant MOMENT = Instant.parse("2030-03-04T15:45:00Z");

    @Autowired
    private DateFormatter dateFormatter;

    @Autowired
    private SettingsService settingsService;

    @Test
    @DisplayName("P4-15: instants are formatted with the configured date format (clock zone)")
    void shouldFormatWithConfiguredPattern_whenSettingIsChanged() {
        settingsService.updateSettings(SU, new AppSettingsDto("dd/MM/yyyy HH:mm", 30, false, "INFO"));

        assertThat(dateFormatter.format(MOMENT)).isEqualTo("04/03/2030 15:45");
    }

    @Test
    @DisplayName("P4-15: the default format is used when the setting was never changed")
    void shouldFormatWithDefaultPattern_whenSettingNeverChanged() {
        assertThat(dateFormatter.format(MOMENT)).isEqualTo("2030-03-04 15:45");
    }

    @Test
    @DisplayName("P4-15: a later change of the setting is applied to the next formatting")
    void shouldApplyNewPattern_whenSettingChangedAgain() {
        settingsService.updateSettings(SU, new AppSettingsDto("dd/MM/yyyy HH:mm", 30, false, "INFO"));
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy.MM.dd", 30, false, "INFO"));

        assertThat(dateFormatter.format(MOMENT)).isEqualTo("2030.03.04");
    }
}
