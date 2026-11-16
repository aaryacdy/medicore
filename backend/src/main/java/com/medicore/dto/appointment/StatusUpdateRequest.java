package com.medicore.dto.appointment;

import com.medicore.entity.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of PATCH /api/appointments/{id}/status. */
public record StatusUpdateRequest(
        @NotNull AppointmentStatus status,
        @Size(max = 500) String cancellationReason) {
}
