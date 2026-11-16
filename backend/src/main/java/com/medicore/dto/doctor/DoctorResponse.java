package com.medicore.dto.doctor;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public record DoctorResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String specialisation,
        String gmcNumber,
        List<DayOfWeek> workingDays,
        LocalTime availableFrom,
        LocalTime availableTo,
        Integer consultationMinutes,
        boolean hasLoginAccount,
        Instant createdAt,
        Instant updatedAt) {
}
