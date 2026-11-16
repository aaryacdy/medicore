package com.medicore.dto.auth;

import com.medicore.entity.RoleName;
import java.util.Set;

/**
 * The logged-in user's profile. patientId / doctorId are filled when the account is
 * linked to a patient or doctor record, so the frontend can show "my" data.
 */
public record CurrentUserResponse(
        Long id,
        String email,
        String fullName,
        Set<RoleName> roles,
        Long patientId,
        Long doctorId) {
}
