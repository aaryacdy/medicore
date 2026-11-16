package com.medicore.dto.appointment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Body of POST/PUT /api/appointments. The end time is not sent by the client –
 * the server calculates it from the doctor's consultation length.
 */
public record AppointmentRequest(
        @NotNull @Positive Long patientId,
        @NotNull @Positive Long doctorId,
        @NotNull LocalDate appointmentDate,
        @NotNull LocalTime startTime,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 2000) String notes) {
}
