package org.codekraken.doc4ai.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

class SettingsServiceTests extends Phase3TestSupport {

    @Autowired
    private SettingsService settingsService;

    @BeforeEach
    void setUp() {
        allow("admin", Scope.global(), "DOCUMENT", "VIEW");
    }

    @Test
    @DisplayName("P3-12: defaults are yyyy-MM-dd HH:mm, 30 days and cleanup disabled")
    void shouldReturnDefaults_whenNothingConfigured() {
        AppSettingsDto settings = settingsService.getSettings(SU);

        assertThat(settings).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false));
    }

    @Test
    @DisplayName("P3-12: Super User changes date format, retention days and cleanup flag")
    void shouldPersistSettings_whenSuperUserUpdates() {
        AppSettingsDto returned = settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true));

        assertThat(returned).isEqualTo(new AppSettingsDto("dd.MM.yyyy", 14, true));
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("dd.MM.yyyy", 14, true));
    }

    @Test
    @DisplayName("P3-12: zero retention days is accepted")
    void shouldAcceptZeroRetention_whenSuperUserUpdates() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd", 0, true));

        assertThat(settingsService.getSettings(SU).rejectedRetentionDays()).isZero();
    }

    @Test
    @DisplayName("P3-12: negative retention days are refused and settings stay unchanged")
    void shouldRefuseNegativeRetention_whenSuperUserUpdates() {
        assertThatThrownBy(() -> settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd", -1, true)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false));
    }

    @Test
    @DisplayName("P3-12: an invalid date pattern is refused and settings stay unchanged")
    void shouldRefuseInvalidPattern_whenSuperUserUpdates() {
        assertThatThrownBy(() -> settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd {", 10, true)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false));
    }

    @Test
    @DisplayName("P3-12: a regular user cannot change settings")
    void shouldDenyUpdate_whenActorIsNotSuperUser() {
        assertThatThrownBy(() -> settingsService.updateSettings("admin", new AppSettingsDto("dd.MM.yyyy", 5, true)))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false));
    }

    @Test
    @DisplayName("P3-12: a settings change is audited")
    void shouldAuditUpdate_whenSettingsChanged() {
        settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true));

        assertThat(auditService.findAll(SU)).filteredOn(record -> "SETTINGS_UPDATE".equals(record.action()))
                .hasSize(1)
                .extracting(AuditRecord::actor)
                .containsExactly(SU);
    }
}
