package org.codekraken.doc4ai.settings.dto;

public record AppSettingsDto(String dateFormat, int rejectedRetentionDays, boolean rejectedCleanupEnabled,
        String logLevel) {
}
