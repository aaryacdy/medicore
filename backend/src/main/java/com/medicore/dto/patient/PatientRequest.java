package com.medicore.dto.patient;

import com.medicore.entity.Gender;
import com.medicore.validation.ValidPhoneNumber;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Body of POST/PUT /api/patients. Only the data needed to run appointments is collected
 * (data minimisation) – no NHS number, no clinical history fields.
 */
public record PatientRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull @Past LocalDate dateOfBirth,
        @NotNull Gender gender,
        @Email @Size(max = 255) String email,
        @NotBlank @ValidPhoneNumber @Size(max = 30) String phone,
        @Size(max = 255) String addressLine,
        @Size(max = 100) String city,
        @Size(max = 20) String postcode,
        @Size(max = 150) String emergencyContactName,
        @ValidPhoneNumber @Size(max = 30) String emergencyContactPhone) {
}
