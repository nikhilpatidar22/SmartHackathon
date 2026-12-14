package com.smarthackathon.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RequiredClaimsValidatorTest {

    private final RequiredClaimsValidator validator = new RequiredClaimsValidator();

    private Jwt.Builder validTokenBuilder() {
        String userId = UUID.randomUUID().toString();
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(userId)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .claim("jti", UUID.randomUUID().toString())
                .claim("userId", userId)
                .claim("email", "participant@example.com")
                .claim("role", "PARTICIPANT");
    }

    @Test
    void acceptsACompleteParticipantToken() {
        OAuth2TokenValidatorResult result = validator.validate(validTokenBuilder().build());
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void acceptsEveryKnownRole() {
        for (String role : new String[]{"PARTICIPANT", "ORGANIZER", "JUDGE", "ADMIN"}) {
            Jwt token = validTokenBuilder().claim("role", role).build();
            assertThat(validator.validate(token).hasErrors()).isFalse();
        }
    }

    @Test
    void rejectsATokenWithoutRole() {
        Jwt token = validTokenBuilder().claims(claims -> claims.remove("role")).build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsAnUnknownRole() {
        Jwt token = validTokenBuilder().claim("role", "SUPERUSER").build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsMismatchedSubjectAndUserId() {
        Jwt token = validTokenBuilder().subject(UUID.randomUUID().toString()).build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsNonUuidUserId() {
        Jwt token = validTokenBuilder()
                .subject("not-a-uuid")
                .claim("userId", "not-a-uuid")
                .build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsATokenWithoutJti() {
        Jwt token = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .claim("userId", UUID.randomUUID().toString())
                .claim("email", "participant@example.com")
                .claim("role", "PARTICIPANT")
                .build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsATokenWithoutExpiry() {
        String userId = UUID.randomUUID().toString();
        Jwt token = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(userId)
                .issuedAt(Instant.now())
                .claim("jti", UUID.randomUUID().toString())
                .claim("userId", userId)
                .claim("email", "participant@example.com")
                .claim("role", "PARTICIPANT")
                .build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }
}
