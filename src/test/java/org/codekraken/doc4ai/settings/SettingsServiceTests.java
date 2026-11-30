package org.codekraken.doc4ai.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.config.LogLevelApplier;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.security.access.AccessDeniedException;

class SettingsServiceTests extends Phase3TestSupport {

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private LoggingSystem loggingSystem;

    @Autowired
    private LogLevelApplier logLevelApplier;

    private LogLevel originalLevel;

    @BeforeEach
    void setUp() {
        allow("admin", Scope.global(), "DOCUMENT", "VIEW");
        originalLevel = appLevel();
    }

    @AfterEach
    void restoreLogLevel() {
        loggingSystem.setLogLevel(APP_PACKAGE, originalLevel);
    }

    private static final String APP_PACKAGE = "org.codekraken.doc4ai";

    private LogLevel appLevel() {
        return loggingSystem.getLoggerConfiguration(APP_PACKAGE).getConfiguredLevel();
    }

    @Test
    @DisplayName("P3-12: defaults are yyyy-MM-dd HH:mm, 30 days and cleanup disabled")
    void shouldReturnDefaults_whenNothingConfigured() {
        AppSettingsDto settings = settingsService.getSettings(SU);

        assertThat(settings).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO"));
    }

    @Test
    @DisplayName("P3-12: Super User changes date format, retention days and cleanup flag")
    void shouldPersistSettings_whenSuperUserUpdates() {
        AppSettingsDto returned = settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true, "INFO"));

        assertThat(returned).isEqualTo(new AppSettingsDto("dd.MM.yyyy", 14, true, "INFO"));
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("dd.MM.yyyy", 14, true, "INFO"));
    }

    @Test
    @DisplayName("P3-12: zero retention days is accepted")
    void shouldAcceptZeroRetention_whenSuperUserUpdates() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd", 0, true, "INFO"));

        assertThat(settingsService.getSettings(SU).rejectedRetentionDays()).isZero();
    }

    @Test
    @DisplayName("P3-12: negative retention days are refused and settings stay unchanged")
    void shouldRefuseNegativeRetention_whenSuperUserUpdates() {
        assertThatThrownBy(() -> settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd", -1, true, "INFO")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO"));
    }

    @Test
    @DisplayName("P3-12: an invalid date pattern is refused and settings stay unchanged")
    void shouldRefuseInvalidPattern_whenSuperUserUpdates() {
        assertThatThrownBy(() -> settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd {", 10, true, "INFO")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO"));
    }

    @Test
    @DisplayName("P3-12: a regular user cannot change settings")
    void shouldDenyUpdate_whenActorIsNotSuperUser() {
        assertThatThrownBy(() -> settingsService.updateSettings("admin", new AppSettingsDto("dd.MM.yyyy", 5, true, "INFO")))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO"));
    }

    @Test
    @DisplayName("P3-12: a settings change is audited")
    void shouldAuditUpdate_whenSettingsChanged() {
        settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true, "INFO"));

        assertThat(auditService.findAll(SU)).filteredOn(record -> "SETTINGS_UPDATE".equals(record.action()))
                .hasSize(1)
                .extracting(AuditRecord::actor)
                .containsExactly(SU);
    }

    @Test
    @DisplayName("OUT-L1: the default log level is INFO")
    void shouldDefaultToInfo_whenNoLevelStored() {
        assertThat(settingsService.getSettings(SU).logLevel()).isEqualTo("INFO");
        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
    }

    @Test
    @DisplayName("OUT-L2: saving DEBUG stores it and applies it to the application logger immediately")
    void shouldApplyLevelImmediately_whenSuperUserSavesDebug() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "DEBUG"));

        assertThat(settingsService.getSettings(SU).logLevel()).isEqualTo("DEBUG");
        assertThat(appLevel()).isEqualTo(LogLevel.DEBUG);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ERROR", "WARN", "INFO", "DEBUG", "TRACE"})
    @DisplayName("OUT-L2: every supported level is accepted and applied")
    void shouldAcceptEverySupportedLevel(String level) {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, level));

        assertThat(appLevel()).isEqualTo(LogLevel.valueOf(level));
    }

    @Test
    @DisplayName("OUT-L3: a stored WARN level is applied to the application logger when re-applied at startup")
    void shouldApplyStoredLevel_whenStartupReapplies() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "WARN"));
        loggingSystem.setLogLevel(APP_PACKAGE, LogLevel.INFO);

        logLevelApplier.apply();

        assertThat(appLevel()).isEqualTo(LogLevel.WARN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VERBOSE", "", "  "})
    @DisplayName("OUT-L4: an unknown or blank level is refused and nothing changes")
    void shouldRefuseInvalidLevel_whenSuperUserUpdates(String level) {
        assertThatThrownBy(() -> settingsService.updateSettings(SU,
                new AppSettingsDto("dd.MM.yyyy", 5, true, level)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO"));
        assertThat(appLevel()).isEqualTo(originalLevel);
    }

    @Test
    @DisplayName("OUT-L4: a null level is refused")
    void shouldRefuseNullLevel_whenSuperUserUpdates() {
        assertThatThrownBy(() -> settingsService.updateSettings(SU,
                new AppSettingsDto("dd.MM.yyyy", 5, true, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("OUT-L5: a regular user cannot read or change the log level")
    void shouldDenyLevelAccess_whenActorIsNotSuperUser() {
        assertThatThrownBy(() -> settingsService.getSettings("admin")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> settingsService.updateSettings("admin",
                new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "TRACE")))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
        assertThat(appLevel()).isEqualTo(originalLevel);
    }

    @Test
    @DisplayName("OUT-L6: a log level change is audited as SETTINGS_UPDATE")
    void shouldAuditLevelChange() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "DEBUG"));

        assertThat(auditService.findAll(SU)).filteredOn(record -> "SETTINGS_UPDATE".equals(record.action()))
                .hasSize(1)
                .extracting(AuditRecord::actor)
                .containsExactly(SU);
    }

    @Test
    @DisplayName("OUT-L7: changing only the level keeps date format, retention and cleanup values")
    void shouldKeepOtherSettings_whenLevelChanges() {
        settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true, "INFO"));

        settingsService.updateSettings(SU, new AppSettingsDto("dd.MM.yyyy", 14, true, "TRACE"));

        assertThat(settingsService.getSettings(SU)).isEqualTo(new AppSettingsDto("dd.MM.yyyy", 14, true, "TRACE"));
    }
}
