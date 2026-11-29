package org.codekraken.doc4ai.audit.dto;

import java.time.Instant;

public record AuditRecord(String actor, String action, String targetType, String targetId, Instant createdAt,
        String details) {
}
