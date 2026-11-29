package org.codekraken.doc4ai.settings;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Formats instants for display with the date format configured in the application settings. */
@Component
@RequiredArgsConstructor
public class DateFormatter {

    private final SettingsService settingsService;
    private final Clock clock;

    public String format(Instant instant) {
        return DateTimeFormatter.ofPattern(settingsService.current().dateFormat())
                .withZone(clock.getZone())
                .format(instant);
    }
}
