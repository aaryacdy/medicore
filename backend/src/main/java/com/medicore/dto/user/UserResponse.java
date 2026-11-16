package com.medicore.dto.user;

import com.medicore.entity.RoleName;
import java.time.Instant;
import java.util.Set;

/** Note: there is intentionally no password / hash field here. */
public record UserResponse(
        Long id,
        String email,
        String fullName,
        Set<RoleName> roles,
        boolean active,
        Instant lastLoginAt,
        Instant createdAt) {
}
