package org.codekraken.doc4ai.changerequest.util;

import org.codekraken.doc4ai.changerequest.domain.ChangeRequest;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;

public final class ChangeRequestMapper {

    private ChangeRequestMapper() {
    }

    public static ChangeRequestDto toDto(ChangeRequest request) {
        return new ChangeRequestDto(request.getId(), request.getDocumentId(), request.getMessage(),
                request.getStatus(), request.getRecipientType(), request.getAssigneeUserId());
    }
}
