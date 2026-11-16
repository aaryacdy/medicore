package com.medicore.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Type-safe binding of the {@code medicore.jwt.*} properties.
 *
 * @param secret            HMAC signing secret – at least 32 bytes. Supplied through the JWT_SECRET environment variable.
 * @param expirationMinutes how long an access token stays valid
 * @param issuer            value written to (and expected in) the "iss" claim
 */
@Validated
@ConfigurationProperties(prefix = "medicore.jwt")
public record JwtProperties(
        @NotBlank String secret,
        @Min(5) long expirationMinutes,
        @NotBlank String issuer) {
}
