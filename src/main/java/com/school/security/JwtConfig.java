package com.school.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.school.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * HMAC-SHA256 signing keys and the two decoders used by the API: one accepts only access tokens (resource server),
 * the other only refresh tokens, so neither kind can be used in place of the other.
 */
@Configuration
public class JwtConfig {

    public static final String CLAIM_TOKEN_TYPE = "token_type";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_SCHOOL_ID = "sid";
    public static final String ACCESS = "access";
    public static final String REFRESH = "refresh";

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);
    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey key;
    private final String issuer;

    public JwtConfig(AppProperties properties) {
        this.key = new SecretKeySpec(keyBytes(properties.getJwt().getSecret()), "HmacSHA256");
        this.issuer = properties.getJwt().getIssuer();
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    /** Used by the resource server for every /api request. */
    @Bean
    public JwtDecoder jwtDecoder() {
        return decoder(ACCESS);
    }

    /** Used only by the refresh endpoint. Not a bean, so it is never picked up as the resource-server decoder. */
    public JwtDecoder refreshTokenDecoder() {
        return decoder(REFRESH);
    }

    private JwtDecoder decoder(String expectedType) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> tokenType = jwt -> expectedType.equals(jwt.getClaimAsString(CLAIM_TOKEN_TYPE))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Wrong token type", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer), tokenType));
        return decoder;
    }

    private static byte[] keyBytes(String secret) {
        if (!StringUtils.hasText(secret)) {
            log.warn("JWT_SECRET is not set: using a random key. Issued API tokens become invalid on restart "
                    + "and are not shared between instances. Set JWT_SECRET in production.");
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            return random;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException notBase64) {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_KEY_BYTES
                    + " bytes. Generate one with: openssl rand -base64 48");
        }
        return bytes;
    }
}
