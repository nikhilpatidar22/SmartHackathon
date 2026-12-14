package com.smarthackathon.config;

import com.smarthackathon.security.AudienceValidator;
import com.smarthackathon.security.RequiredClaimsValidator;
import com.smarthackathon.security.RevokedTokenChecker;
import com.smarthackathon.security.RevokedTokenValidator;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.io.InputStream;
import java.security.interfaces.RSAPublicKey;
import java.util.Objects;

/**
 * Configures JWT validation for the resource server.
 *
 * The Express auth service signs tokens with an RSA private key; this service
 * loads only the matching public key. Issuer, audience, expiry, required
 * claims and the revocation blacklist are all validated on every request.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    @Bean
    public NimbusJwtDecoder jwtDecoder(
            JwtProperties properties,
            RequiredClaimsValidator requiredClaimsValidator,
            RevokedTokenChecker revokedTokenChecker) {

        RSAPublicKey publicKey = loadPublicKey(properties.publicKeyPath());

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();

        // createDefaultWithIssuer adds timestamp (exp/nbf) and issuer checks.
        OAuth2TokenValidator<Jwt> validators = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                new AudienceValidator(properties.audience()),
                requiredClaimsValidator,
                new RevokedTokenValidator(revokedTokenChecker));

        decoder.setJwtValidator(validators);
        return decoder;
    }

    private static RSAPublicKey loadPublicKey(String location) {
        Objects.requireNonNull(location, "app.jwt.public-key-path must be set");

        Resource resource = location.startsWith("classpath:")
                ? new ClassPathResource(location.substring("classpath:".length()))
                : new FileSystemResource(location);

        if (!resource.exists()) {
            throw new IllegalStateException(
                    "JWT public key not found at " + location
                            + ". Generate the key pair in auth-service with 'npm run keys:generate', "
                            + "or set JWT_PUBLIC_KEY_PATH to the jwt-public.pem file.");
        }

        try (InputStream inputStream = resource.getInputStream()) {
            return RsaKeyConverters.x509().convert(inputStream);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not read the JWT public key at " + location, exception);
        }
    }
}
