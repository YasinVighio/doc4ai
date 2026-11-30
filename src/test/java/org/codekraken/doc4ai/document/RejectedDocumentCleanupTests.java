package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;

import jakarta.persistence.EntityManager;

class RejectedDocumentCleanupTests extends Phase3TestSupport {

    private static final Duration THIRTY_DAYS = Duration.ofDays(30);

    @Autowired
    private RejectedDocumentCleanupJob cleanupJob;

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private EntityManager entityManager;

    private DocumentTypeDto type;
    private WorkspaceDto ws;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("approver", Scope.workspace(ws.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
    }

    private void configure(int retentionDays, boolean enabled) {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", retentionDays, enabled, "INFO"));
    }

    private DocumentDto rejected(String title, RejectionDisposition disposition, Duration age) {
        DocumentDto created = createDoc("author", type.id(), inWorkspace(ws.id()), title);
        documentService.rejectDocument("approver", created.id());
        DocumentDto flagged = documentService.chooseRejectedDisposition("author", created.id(), disposition);
        ageRejection(flagged.id(), age);
        return flagged;
    }

    private void ageRejection(long documentId, Duration age) {
        Instant rejectedAt = NOW.minus(age);
        entityManager.flush();
        jdbc.update("update document set rejected_at = ? where id = ?",
                OffsetDateTime.ofInstant(rejectedAt, ZoneOffset.UTC), documentId);
        entityManager.clear();
    }

    private boolean exists(long documentId) {
        Integer count = jdbc.queryForObject("select count(*) from document where id = ?", Integer.class, documentId);
        return 0 < count;
    }

    @Test
    @DisplayName("P3-13: a flagged rejected document is deleted once retention days have elapsed")
    void shouldDeleteDocument_whenRetentionElapsed() {
        configure(30, true);
        DocumentDto old = rejected("Old", RejectionDisposition.DELETE_AFTER_RETENTION, THIRTY_DAYS);

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isEqualTo(1);
        assertThat(exists(old.id())).isFalse();
    }

    @Test
    @DisplayName("P3-13: deleting a rejected document also removes its reviews")
    void shouldDeleteReviews_whenDocumentDeleted() {
        configure(30, true);
        DocumentDto old = rejected("Old", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(60));

        cleanupJob.runCleanup();

        Integer reviews = jdbc.queryForObject("select count(*) from document_review where document_id = ?",
                Integer.class, old.id());
        assertThat(reviews).isZero();
    }

    @Test
    @DisplayName("P3-14: a document one second inside the retention period is kept")
    void shouldKeepDocument_whenOneSecondBeforeRetentionElapsed() {
        configure(30, true);
        DocumentDto recent = rejected("Recent", RejectionDisposition.DELETE_AFTER_RETENTION,
                THIRTY_DAYS.minusSeconds(1));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(recent.id())).isTrue();
    }

    @Test
    @DisplayName("P3-14: a rejected document kept private is never deleted")
    void shouldKeepDocument_whenAuthorKeptItPrivate() {
        configure(30, true);
        DocumentDto kept = rejected("Kept", RejectionDisposition.KEEP_PRIVATE, Duration.ofDays(365));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(kept.id())).isTrue();
    }

    @Test
    @DisplayName("P3-14: a rejected document without chosen disposition is kept")
    void shouldKeepDocument_whenNoDispositionChosen() {
        configure(30, true);
        DocumentDto created = createDoc("author", type.id(), inWorkspace(ws.id()), "Undecided");
        documentService.rejectDocument("approver", created.id());
        ageRejection(created.id(), Duration.ofDays(365));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(created.id())).isTrue();
    }

    @Test
    @DisplayName("P3-14: published and pending documents are kept")
    void shouldKeepDocuments_whenPublishedOrPending() {
        configure(30, true);
        DocumentDto publishedDoc = createDoc("author", type.id(), inWorkspace(ws.id()), "Published");
        documentService.approveDocument("approver", publishedDoc.id());
        DocumentDto pendingDoc = createDoc("author", type.id(), inWorkspace(ws.id()), "Pending");
        clock.advance(Duration.ofDays(365));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(publishedDoc.id())).isTrue();
        assertThat(exists(pendingDoc.id())).isTrue();
    }

    @Test
    @DisplayName("P3-14: only the expired document is removed when several exist")
    void shouldDeleteOnlyExpiredDocuments_whenMixed() {
        configure(30, true);
        DocumentDto expired = rejected("Expired", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(31));
        DocumentDto recent = rejected("Recent", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(1));
        DocumentDto kept = rejected("Kept", RejectionDisposition.KEEP_PRIVATE, Duration.ofDays(400));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isEqualTo(1);
        assertThat(exists(expired.id())).isFalse();
        assertThat(exists(recent.id())).isTrue();
        assertThat(exists(kept.id())).isTrue();
    }

    @Test
    @DisplayName("P3-15: cleanup uses the currently configured retention days")
    void shouldUseCurrentRetention_whenSettingChanged() {
        configure(30, true);
        DocumentDto tenDaysOld = rejected("Ten days", RejectionDisposition.DELETE_AFTER_RETENTION,
                Duration.ofDays(10));

        int deletedWithThirty = cleanupJob.runCleanup();
        configure(7, true);
        int deletedWithSeven = cleanupJob.runCleanup();

        assertThat(deletedWithThirty).isZero();
        assertThat(deletedWithSeven).isEqualTo(1);
        assertThat(exists(tenDaysOld.id())).isFalse();
    }

    @Test
    @DisplayName("P3-16: cleanup is disabled by default and deletes nothing")
    void shouldDeleteNothing_whenCleanupNeverEnabled() {
        DocumentDto old = rejected("Old", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(365));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(old.id())).isTrue();
    }

    @Test
    @DisplayName("P3-16: cleanup explicitly disabled deletes nothing")
    void shouldDeleteNothing_whenCleanupDisabled() {
        configure(30, false);
        DocumentDto old = rejected("Old", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(365));

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isZero();
        assertThat(exists(old.id())).isTrue();
    }

    @Test
    @DisplayName("P3-17: the cleanup job is scheduled with a configurable daily cron")
    void shouldBeScheduled_withConfigurableCron() {
        List<Scheduled> schedules = Arrays.stream(RejectedDocumentCleanupJob.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(Scheduled.class))
                .filter(Objects::nonNull)
                .toList();

        assertThat(schedules).hasSize(1);
        assertThat(schedules.get(0).cron()).contains("doc4ai.cleanup.cron").contains("0 0 3 * * *");
    }

    @Test
    @DisplayName("P3-17: the scheduled method is the one that deletes documents")
    void shouldScheduleRunCleanup_whenJobInspected() {
        Method scheduled = Arrays.stream(RejectedDocumentCleanupJob.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Scheduled.class))
                .findFirst()
                .orElseThrow();

        assertThat(scheduled.getName()).isEqualTo("runCleanup");
    }

    @Test
    @DisplayName("P3-17: cleanup audits REJECTED_CLEANUP with the number removed")
    void shouldAuditCount_whenDocumentsRemoved() {
        configure(30, true);
        rejected("Old one", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(40));
        rejected("Old two", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(50));

        cleanupJob.runCleanup();

        assertThat(auditService.findAll(SU)).filteredOn(record -> "REJECTED_CLEANUP".equals(record.action()))
                .hasSize(1)
                .extracting(AuditRecord::details)
                .allMatch(details -> details.contains("2"));
    }

    @Test
    @DisplayName("P3-17: the cleanup audit contains only the count, no document titles")
    void shouldNotAuditTitles_whenDocumentsRemoved() {
        configure(30, true);
        rejected("Secret roadmap", RejectionDisposition.DELETE_AFTER_RETENTION, Duration.ofDays(40));

        cleanupJob.runCleanup();

        assertThat(auditService.findAll(SU)).filteredOn(record -> "REJECTED_CLEANUP".equals(record.action()))
                .extracting(AuditRecord::details)
                .noneMatch(details -> details.contains("Secret roadmap"));
    }
}
