package com.smarthackathon.security;

import com.smarthackathon.entity.Role;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Rejects structurally incomplete or tampered identity tokens, even if the
 * signature is valid. Checks the claims this application depends on:
 * userId, email, role, jti and sub.
 */
@Component
public class RequiredClaimsValidator implements OAuth2TokenValidator<Jwt> {

    private static final Set<String> VALID_ROLES = Arrays.stream(Role.values())
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String userId = token.getClaimAsString("userId");
        String email = token.getClaimAsString("email");
        String role = token.getClaimAsString("role");

        if (isBlank(userId) || isBlank(email) || isBlank(role)) {
            return failure("The token is missing required claims");
        }

        if (!VALID_ROLES.contains(role)) {
            return failure("The token contains an unknown role");
        }

        if (!userId.equals(token.getSubject())) {
            return failure("The token subject does not match its user id");
        }

        if (!isUuid(userId) || isBlank(token.getId())) {
            return failure("The token contains an invalid identifier");
        }

        if (token.getIssuedAt() == null || token.getExpiresAt() == null) {
            return failure("The token is missing required timing claims");
        }

        return OAuth2TokenValidatorResult.success();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static OAuth2TokenValidatorResult failure(String description) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", description, null));
    }
}
