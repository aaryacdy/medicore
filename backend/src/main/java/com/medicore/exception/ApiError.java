package com.medicore.exception;

import java.time.Instant;
import java.util.List;

/**
 * The single JSON error shape returned by every endpoint, for example:
 * <pre>
 * { "timestamp": "...", "status": 409, "error": "Conflict",
 *   "message": "Dr Anika Patel already has an appointment at that time",
 *   "path": "/api/appointments", "fieldErrors": [] }
 * </pre>
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldValidationError> fieldErrors) {

    public record FieldValidationError(String field, String message) {
    }
}
