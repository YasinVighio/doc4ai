package org.codekraken.doc4ai.changerequest.dto;

import org.codekraken.doc4ai.changerequest.domain.ChangeRequestStatus;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;

public record ChangeRequestDto(long id, long documentId, String message, ChangeRequestStatus status,
        RecipientType recipientType, Long assigneeUserId) {
}
