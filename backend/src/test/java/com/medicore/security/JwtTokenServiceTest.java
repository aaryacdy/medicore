package com.medicore.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medicore.config.JwtProperties;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import com.medicore.support.TestData;
import java.time.Clock;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Uses the REAL Nimbus encoder/decoder (no mocks) to prove that tokens we issue are
 * accepted, and tampered or foreign tokens are rejected.
 */
class JwtTokenServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long";

    private final JwtConfig jwtConfig = new JwtConfig();
    private JwtTokenService tokenService;
    private JwtDecoder decoder;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(SECRET, 60, "medicore-api");
        SecretKey key = jwtConfig.jwtSigningKey(properties);
        // System clock here: the decoder validates "exp" against the real current time
        tokenService = new JwtTokenService(jwtConfig.jwtEncoder(key), properties, Clock.systemUTC());
        decoder = jwtConfig.jwtDecoder(key, properties);
    }

    @Test
    @DisplayName("issued token contains email, user id and roles, and passes verification")
    void issuedTokenRoundTrips() {
        UserAccount admin = TestData.user(7, "admin@medicore.example", RoleName.ADMIN);

        String token = tokenService.issueToken(admin).value();
        Jwt jwt = decoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo("admin@medicore.example");
        assertThat(((Number) jwt.getClaim(JwtTokenService.CLAIM_USER_ID)).longValue()).isEqualTo(7L);
        assertThat(jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES)).containsExactly("ADMIN");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    @DisplayName("a token whose payload was edited (e.g. role escalation) is rejected")
    void tamperedTokenIsRejected() {
        String token = tokenService.issueToken(TestData.user(8, "pat@example.com", RoleName.PATIENT)).value();
        String[] parts = token.split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(parts[1])).replace("PATIENT", "ADMIN").getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("a token signed with a different secret is rejected")
    void tokenFromAnotherKeyIsRejected() {
        JwtProperties otherProps = new JwtProperties("a-completely-different-secret-of-32-bytes!!", 60, "medicore-api");
        SecretKey otherKey = jwtConfig.jwtSigningKey(otherProps);
        JwtTokenService otherIssuer = new JwtTokenService(jwtConfig.jwtEncoder(otherKey), otherProps, Clock.systemUTC());
        String foreignToken = otherIssuer.issueToken(TestData.user(9, "x@example.com", RoleName.ADMIN)).value();

        assertThatThrownBy(() -> decoder.decode(foreignToken)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("secrets shorter than 32 bytes are refused at startup")
    void shortSecretIsRefused() {
        JwtProperties weak = new JwtProperties("too-short", 60, "medicore-api");
        assertThatThrownBy(() -> jwtConfig.jwtSigningKey(weak))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }
}
