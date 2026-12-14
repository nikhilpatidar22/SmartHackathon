package com.smarthackathon.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Looks up the access-token blacklist written by the Express auth service.
 * This makes logout effective across both services.
 */
@Component
public class RevokedTokenChecker {

    private final JdbcTemplate jdbcTemplate;

    public RevokedTokenChecker(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isRevoked(UUID jti) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM revoked_access_tokens WHERE jti = ? AND expires_at > now()",
                Integer.class,
                jti);
        return count != null && count > 0;
    }
}
