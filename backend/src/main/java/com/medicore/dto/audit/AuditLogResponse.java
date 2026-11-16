package com.medicore.dto.audit;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String actorEmail,
        String action,
        String entityType,
        Long entityId,
        String details,
        Instant createdAt) {
}
