package com.school.security;

import com.school.tenancy.SchoolScope;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Turns a validated access token into the same {@link SecurityUser} principal the web login uses, so services,
 * auditing and {@code @PreAuthorize} rules work identically for API calls. Roles and the enabled flag are read from
 * the database on every request: disabling an account or changing its roles takes effect immediately, not when the
 * token expires.
 */
@Component
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final CustomUserDetailsService userDetailsService;

    public JwtUserAuthenticationConverter(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        SecurityUser user = userDetailsService.loadForToken(jwt);
        if (!user.isEnabled()) {
            throw new DisabledException("Account is disabled");
        }
        SchoolScope.set(user.getSchoolId());   // for the rest of the request; SchoolScopeFilter clears it
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        auth.setDetails(jwt);
        return auth;
    }
}
