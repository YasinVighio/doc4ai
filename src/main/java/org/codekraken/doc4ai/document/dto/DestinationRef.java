package org.codekraken.doc4ai.document.dto;

import org.codekraken.doc4ai.document.domain.DestinationType;

/** Where a document lives or should go; {@code id} is null for {@link DestinationType#PRIVATE}. */
public record DestinationRef(DestinationType type, Long id) {
}
