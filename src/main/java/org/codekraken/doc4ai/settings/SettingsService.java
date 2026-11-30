package org.codekraken.doc4ai.settings;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.config.LogLevelApplier;
import org.codekraken.doc4ai.settings.domain.AppSetting;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private static final String DATE_FORMAT = "date_format";
    private static final String RETENTION_DAYS = "rejected_retention_days";
    private static final String CLEANUP_ENABLED = "rejected_cleanup_enabled";
    private static final String LOG_LEVEL = "log_level";

    private static final AppSettingsDto DEFAULTS = new AppSettingsDto("yyyy-MM-dd HH:mm", 30, false, "INFO");

    private final AppSettingRepository repository;
    private final UserAccountService userAccounts;
    private final AuditService auditService;
    private final LoggingSystem loggingSystem;

    @Transactional(readOnly = true)
    public AppSettingsDto getSettings(String actor) {
        requireSuperUser(actor);
        return current();
    }

    /** Current values without a permission check, for internal jobs. */
    @Transactional(readOnly = true)
    public AppSettingsDto current() {
        return new AppSettingsDto(
                read(DATE_FORMAT).orElse(DEFAULTS.dateFormat()),
                read(RETENTION_DAYS).map(Integer::parseInt).orElse(DEFAULTS.rejectedRetentionDays()),
                read(CLEANUP_ENABLED).map(Boolean::parseBoolean).orElse(DEFAULTS.rejectedCleanupEnabled()),
                read(LOG_LEVEL).orElse(DEFAULTS.logLevel()));
    }

    @Transactional
    public AppSettingsDto updateSettings(String actor, AppSettingsDto settings) {
        requireSuperUser(actor);
        validate(settings);
        write(DATE_FORMAT, settings.dateFormat());
        write(RETENTION_DAYS, String.valueOf(settings.rejectedRetentionDays()));
        write(CLEANUP_ENABLED, String.valueOf(settings.rejectedCleanupEnabled()));
        String level = settings.logLevel().trim().toUpperCase(Locale.ROOT);
        write(LOG_LEVEL, level);
        auditService.record(actor, "SETTINGS_UPDATE", "SETTINGS", null, null);
        LogLevelApplier.applyTo(loggingSystem, level);
        return new AppSettingsDto(settings.dateFormat(), settings.rejectedRetentionDays(),
                settings.rejectedCleanupEnabled(), level);
    }

    private static void validate(AppSettingsDto settings) {
        if (settings == null || settings.dateFormat() == null || settings.dateFormat().isBlank()) {
            throw new IllegalArgumentException("Date format is required");
        }
        if (settings.logLevel() == null || !LogLevelApplier.isSupported(settings.logLevel())) {
            throw new IllegalArgumentException("Log level must be one of ERROR, WARN, INFO, DEBUG, TRACE");
        }
        if (settings.rejectedRetentionDays() < 0) {
            throw new IllegalArgumentException("Retention days must not be negative");
        }
        try {
            DateTimeFormatter.ofPattern(settings.dateFormat());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid date format pattern", e);
        }
    }

    private void requireSuperUser(String actor) {
        boolean superUser = userAccounts.findByUsername(actor)
                .filter(UserAccount::active)
                .map(UserAccount::superUser)
                .orElse(false);
        if (!superUser) {
            throw new AccessDeniedException("Only the Super User may manage settings");
        }
    }

    private Optional<String> read(String key) {
        return repository.findById(key).map(AppSetting::getValue);
    }

    private void write(String key, String value) {
        repository.findById(key).ifPresentOrElse(setting -> setting.setValue(value),
                () -> repository.save(new AppSetting(key, value)));
    }
}
