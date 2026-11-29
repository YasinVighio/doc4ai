package org.codekraken.doc4ai.document.dto;

import java.time.Instant;

import org.codekraken.doc4ai.document.domain.ReviewDecision;

public record ReviewDto(String reviewer, ReviewDecision decision, Instant createdAt) {
}
