package org.codekraken.doc4ai.changerequest.dto;

import org.codekraken.doc4ai.changerequest.domain.RecipientType;

/** {@code targetUserId} is required for {@link RecipientType#USER} and ignored otherwise. */
public record SubmitChangeRequest(String message, RecipientType recipientType, Long targetUserId) {
}
