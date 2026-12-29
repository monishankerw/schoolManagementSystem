package com.school.security;

import com.school.config.AppProperties;
import com.school.dto.auth.TokenResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Issues access/refresh token pairs and exchanges a valid refresh token for a new pair. */
@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final JwtConfig jwtConfig;
    private final CustomUserDetailsService userDetailsService;
    private final AppProperties.Jwt settings;

    public JwtTokenService(JwtEncoder encoder, JwtConfig jwtConfig, CustomUserDetailsService userDetailsService,
                           AppProperties properties) {
        this.encoder = encoder;
        this.jwtConfig = jwtConfig;
        this.userDetailsService = userDetailsService;
        this.settings = properties.getJwt();
    }

    public TokenResponse issue(SecurityUser user) {
        Instant now = Instant.now();
        Duration accessTtl = Duration.ofMinutes(settings.getAccessTokenMinutes());
        Duration refreshTtl = Duration.ofDays(settings.getRefreshTokenDays());
        List<String> roles = user.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        String access = encode(user, JwtConfig.ACCESS, now, accessTtl, roles);
        String refresh = encode(user, JwtConfig.REFRESH, now, refreshTtl, null);
        return new TokenResponse(access, refresh, "Bearer", accessTtl.toSeconds(), user.getUsername(), roles);
    }

    /** Validates the refresh token, reloads the user (so disabled accounts and role changes apply) and rotates both tokens. */
    public TokenResponse refresh(String refreshToken) {
        Jwt jwt;
        try {
            jwt = jwtConfig.refreshTokenDecoder().decode(refreshToken);
        } catch (JwtException e) {
            throw new InvalidTokenException("Invalid or expired refresh token");
        }
        SecurityUser user = userDetailsService.loadForToken(jwt);
        if (!user.isEnabled()) {
            throw new DisabledException("Account is disabled");
        }
        return issue(user);
    }

    private String encode(SecurityUser user, String type, Instant now, Duration ttl, List<String> roles) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(settings.getIssuer())
                .subject(user.getUsername())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim(JwtConfig.CLAIM_USER_ID, user.getId())
                .claim(JwtConfig.CLAIM_SCHOOL_ID, user.getSchoolId())
                .claim(JwtConfig.CLAIM_TOKEN_TYPE, type);
        if (roles != null) {
            claims.claim(JwtConfig.CLAIM_ROLES, roles);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
