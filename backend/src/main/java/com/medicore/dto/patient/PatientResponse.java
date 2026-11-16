package com.medicore.dto.patient;

import com.medicore.entity.Gender;
import java.time.Instant;
import java.time.LocalDate;

public record PatientResponse(
        Long id,
        String patientNumber,
        String firstName,
        String lastName,
        String fullName,
        LocalDate dateOfBirth,
        int age,
        Gender gender,
        String email,
        String phone,
        String addressLine,
        String city,
        String postcode,
        String emergencyContactName,
        String emergencyContactPhone,
        boolean hasLoginAccount,
        Instant createdAt,
        Instant updatedAt) {
}
