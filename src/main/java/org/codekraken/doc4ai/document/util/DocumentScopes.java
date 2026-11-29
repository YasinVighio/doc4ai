package org.codekraken.doc4ai.document.util;

import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.security.dto.Scope;

/** Maps a document destination to the permission scope that governs it. */
public final class DocumentScopes {

    private DocumentScopes() {
    }

    /** The scope of an organisation destination, or {@code null} for private destinations. */
    public static Scope of(DestinationType type, Long destinationId) {
        return switch (type) {
            case WORKSPACE -> Scope.workspace(destinationId);
            case DOC_GROUP -> Scope.docGroup(destinationId);
            default -> null;
        };
    }
}
