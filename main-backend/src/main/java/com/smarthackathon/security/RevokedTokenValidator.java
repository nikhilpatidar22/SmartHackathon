package com.smarthackathon.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Runs after signature/issuer/audience validation. A token whose jti is in the
 * revocation table is rejected, which is what makes logout immediate.
 *
 * Database failures fail closed: if revocation status cannot be verified, the
 * token is refused rather than accepted.
 */
public class RevokedTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final Logger log = LoggerFactory.getLogger(RevokedTokenValidator.class);

    private final RevokedTokenChecker revokedTokenChecker;

    public RevokedTokenValidator(RevokedTokenChecker revokedTokenChecker) {
        this.revokedTokenChecker = revokedTokenChecker;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        UUID jti;
        try {
            jti = UUID.fromString(token.getId());
        } catch (RuntimeException exception) {
            return failure("The token id is invalid");
        }

        try {
            if (revokedTokenChecker.isRevoked(jti)) {
                return failure("The token has been revoked");
            }
        } catch (DataAccessException exception) {
            log.error("Could not check access-token revocation status", exception);
            return failure("The token could not be validated");
        }

        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult failure(String description) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", description, null));
    }
}
