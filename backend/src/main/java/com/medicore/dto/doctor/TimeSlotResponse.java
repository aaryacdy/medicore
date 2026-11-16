package com.medicore.dto.doctor;

import java.time.LocalTime;

/** One bookable slot returned by GET /api/doctors/{id}/available-slots. */
public record TimeSlotResponse(LocalTime startTime, LocalTime endTime) {
}
