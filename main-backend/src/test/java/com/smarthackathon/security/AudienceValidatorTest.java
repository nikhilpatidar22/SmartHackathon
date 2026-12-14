package com.smarthackathon.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AudienceValidatorTest {

    private static final String API_AUDIENCE = "smart-hackathon-api";

    private final AudienceValidator validator = new AudienceValidator(API_AUDIENCE);

    private Jwt.Builder tokenBuilder() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-id")
                .claim("userId", "user-id");
    }

    @Test
    void acceptsTheConfiguredAudience() {
        Jwt token = tokenBuilder().audience(List.of(API_AUDIENCE)).build();
        assertThat(validator.validate(token).hasErrors()).isFalse();
    }

    @Test
    void rejectsADifferentAudience() {
        Jwt token = tokenBuilder().audience(List.of("some-other-service")).build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsATokenWithoutAudience() {
        Jwt token = tokenBuilder().build();
        assertThat(validator.validate(token).hasErrors()).isTrue();
    }
}
