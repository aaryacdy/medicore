package com.medicore.dto.doctor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

/** Body of PATCH /api/doctors/{id}/availability – a doctor can edit their own hours. */
public record AvailabilityRequest(
        @NotEmpty Set<DayOfWeek> workingDays,
        @NotNull LocalTime availableFrom,
        @NotNull LocalTime availableTo,
        @NotNull @Min(10) @Max(120) Integer consultationMinutes) {
}
