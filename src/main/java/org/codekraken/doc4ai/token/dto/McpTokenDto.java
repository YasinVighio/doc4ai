package org.codekraken.doc4ai.token.dto;

import java.time.Instant;

public record McpTokenDto(long id, String name, Instant expiresAt, Instant createdAt) {
}
