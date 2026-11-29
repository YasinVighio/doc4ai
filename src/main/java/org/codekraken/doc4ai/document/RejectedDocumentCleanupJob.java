package org.codekraken.doc4ai.document;

import java.time.Clock;
import java.time.Duration;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RejectedDocumentCleanupJob {

    private static final String SYSTEM_ACTOR = "system";

    private final SettingsService settingsService;
    private final DocumentCleanupService cleanupService;
    private final AuditService auditService;
    private final Clock clock;

    /** Deletes expired rejected documents when cleanup is enabled; returns how many were removed. */
    @Scheduled(cron = "${doc4ai.cleanup.cron:0 0 3 * * *}")
    @Transactional
    public int runCleanup() {
        AppSettingsDto settings = settingsService.current();
        if (!settings.rejectedCleanupEnabled()) {
            return 0;
        }
        int deleted = cleanupService.deleteRejectedUntil(
                clock.instant().minus(Duration.ofDays(settings.rejectedRetentionDays())));
        if (0 < deleted) {
            auditService.record(SYSTEM_ACTOR, "REJECTED_CLEANUP", "DOCUMENT", null, "Deleted " + deleted);
        }
        return deleted;
    }
}
