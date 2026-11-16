package com.medicore.dto.user;

import com.medicore.entity.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users (ADMIN only). Creates a staff account.
 * When role is DOCTOR, doctorId links the account to an existing doctor profile.
 */
public record CreateUserRequest(
        @NotBlank @Size(max = 150) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank
        @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain at least one letter and one number")
        String password,
        @NotNull RoleName role,
        @Positive Long doctorId) {

    @Override
    public String toString() {
        return "CreateUserRequest[email=" + email + ", role=" + role + ", password=***]";
    }
}
