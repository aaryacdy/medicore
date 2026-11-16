package com.medicore.dto.doctor;

import com.medicore.validation.ValidPhoneNumber;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

public record DoctorRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @ValidPhoneNumber @Size(max = 30) String phone,
        @NotBlank @Size(max = 100) String specialisation,
        @NotBlank @Pattern(regexp = "^[0-9]{7}$", message = "must be exactly 7 digits") String gmcNumber,
        @NotEmpty Set<DayOfWeek> workingDays,
        @NotNull LocalTime availableFrom,
        @NotNull LocalTime availableTo,
        @NotNull @Min(10) @Max(120) Integer consultationMinutes) {
}
