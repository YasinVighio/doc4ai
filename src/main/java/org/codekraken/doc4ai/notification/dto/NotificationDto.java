package org.codekraken.doc4ai.notification.dto;

import java.time.Instant;

public record NotificationDto(long id, String type, Long documentId, String message, boolean read,
        Instant createdAt) {
}
