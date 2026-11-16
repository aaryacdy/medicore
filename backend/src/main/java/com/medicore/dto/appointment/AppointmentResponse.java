package com.medicore.dto.appointment;

import com.medicore.entity.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** Flattened view: includes names so the frontend does not need extra requests. */
public record AppointmentResponse(
        Long id,
        Long patientId,
        String patientName,
        Long doctorId,
        String doctorName,
        String doctorSpecialisation,
        LocalDate appointmentDate,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        String reason,
        String notes,
        String cancellationReason,
        Instant createdAt,
        Instant updatedAt) {
}
