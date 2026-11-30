package org.codekraken.doc4ai.config;

import java.util.List;
import java.util.Locale;

import org.codekraken.doc4ai.settings.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Applies the stored log level to the application package. Application code must never log passwords, tokens or
 * database credentials.
 */
@Component
@RequiredArgsConstructor
public class LogLevelApplier {

    static final String APPLICATION_PACKAGE = "org.codekraken.doc4ai";
    private static final List<String> SUPPORTED = List.of("ERROR", "WARN", "INFO", "DEBUG", "TRACE");
    private static final Logger LOG = LoggerFactory.getLogger(LogLevelApplier.class);

    private final SettingsService settingsService;
    private final LoggingSystem loggingSystem;

    @EventListener(ApplicationReadyEvent.class)
    void applyAtStartup() {
        try {
            apply();
        } catch (RuntimeException e) {
            applyTo(loggingSystem, "INFO");
            LOG.warn("Stored log level could not be read; using INFO");
        }
    }

    /** Applies the level currently stored in the settings. */
    public void apply() {
        applyTo(loggingSystem, settingsService.current().logLevel());
    }

    public static boolean isSupported(String level) {
        return level != null && SUPPORTED.contains(level.trim().toUpperCase(Locale.ROOT));
    }

    public static void applyTo(LoggingSystem loggingSystem, String level) {
        if (!isSupported(level)) {
            throw new IllegalArgumentException("Unsupported log level");
        }
        loggingSystem.setLogLevel(APPLICATION_PACKAGE, LogLevel.valueOf(level.trim().toUpperCase(Locale.ROOT)));
    }
}
