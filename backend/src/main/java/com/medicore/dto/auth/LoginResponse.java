package com.medicore.dto.auth;

import java.time.Instant;

/** Returned after a successful login or registration. */
public record LoginResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        CurrentUserResponse user) {
}
