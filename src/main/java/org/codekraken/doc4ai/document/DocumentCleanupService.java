package org.codekraken.doc4ai.document;

import java.time.Instant;
import java.util.List;

import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Bulk removal of documents when their container or owner goes away. No permission checks: internal use. */
@Service
@RequiredArgsConstructor
public class DocumentCleanupService {

    private final DocumentRepository repository;
    private final NotificationService notifications;

    @Transactional
    public void deleteInPrivateGroup(long privateGroupId) {
        repository.deleteAll(repository.findByDestinationTypeAndDestinationIdOrderByIdAsc(
                DestinationType.PRIVATE_GROUP, privateGroupId));
        repository.flush();
    }

    /** Deletes the user's private documents; organisation documents stay with the author's name snapshot. */
    @Transactional
    public void removePersonalContentOf(long userId) {
        repository.deleteAll(repository.findByStatusAndAuthorId(DocumentStatus.PRIVATE, userId));
        repository.flush();
        for (Document document : repository.findByAuthorId(userId)) {
            document.setAuthorId(null);
        }
        repository.flush();
    }

    /** Deletes rejected documents flagged for deletion that were rejected at or before the cutoff. */
    @Transactional
    public int deleteRejectedUntil(Instant cutoff) {
        List<Document> expired = repository.findByStatusAndRejectionDispositionAndRejectedAtLessThanEqual(
                DocumentStatus.REJECTED, RejectionDisposition.DELETE_AFTER_RETENTION, cutoff);
        for (Document document : expired) {
            notifications.notifyUser(document.getAuthorId(), NotificationType.REJECTED_DOCUMENT_CLEANED_UP, null,
                    "Your rejected document \"" + document.getTitle() + "\" was deleted after the retention period");
        }
        repository.deleteAll(expired);
        repository.flush();
        return expired.size();
    }
}
