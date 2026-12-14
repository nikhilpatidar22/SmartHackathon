package com.smarthackathon.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings shared with the Express auth service.
 *
 * The main backend only needs the public key: it validates signatures but
 * never issues tokens. Values come from environment variables (see
 * application.yml).
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String publicKeyPath,
        String issuer,
        String audience
) {
}
