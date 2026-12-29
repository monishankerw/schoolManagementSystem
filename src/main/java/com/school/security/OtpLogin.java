package com.school.security;

import com.school.exception.RateLimitExceededException;
import com.school.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.stereotype.Component;

/**
 * Sign-in with the code sent by email: {@code POST /login/otp/verify}. A normal Spring Security login filter, so the
 * session is renewed and counted, and trial rules, audit and landing page are those of {@link LoginSuccessHandler}.
 */
@Component
public class OtpLogin {

    public static final String PATH = "/login/otp/verify";
    /** Session attribute: the address the code was sent to, for the page that asks for the code. */
    public static final String EMAIL = "otp.login.email";

    private final OtpService otpService;
    private final LoginSuccessHandler successHandler;

    public OtpLogin(OtpService otpService, LoginSuccessHandler successHandler) {
        this.otpService = otpService;
        this.successHandler = successHandler;
    }

    /** One message for every reason: it must not reveal which addresses are registered. */
    public SecurityUser authenticate(String email, String code) {
        SecurityUser user = otpService.checkLoginCode(email, code).map(SecurityUser::new)
                .orElseThrow(() -> new BadCredentialsException("Wrong or expired code"));
        new AccountStatusUserDetailsChecker().check(user);
        return user;
    }

    public AbstractHttpConfigurer<?, HttpSecurity> configurer() {
        return new Configurer();
    }

    private class Configurer extends AbstractHttpConfigurer<Configurer, HttpSecurity> {
        @Override
        public void configure(HttpSecurity http) {
            LoginFilter filter = new LoginFilter();
            filter.setAuthenticationManager(http.getSharedObject(AuthenticationManager.class));
            filter.setSessionAuthenticationStrategy(http.getSharedObject(SessionAuthenticationStrategy.class));
            filter.setSecurityContextRepository(new HttpSessionSecurityContextRepository());
            filter.setAuthenticationSuccessHandler(successHandler);
            filter.setAuthenticationFailureHandler((request, response, e) -> response.sendRedirect(request.getContextPath()
                    + "/login/otp/code?" + (e.getCause() instanceof RateLimitExceededException ? "wait" : "error")));
            http.addFilterAfter(filter, UsernamePasswordAuthenticationFilter.class);
        }
    }

    private class LoginFilter extends AbstractAuthenticationProcessingFilter {
        LoginFilter() {
            super(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, PATH));
        }

        @Override
        public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response)
                throws AuthenticationException {
            Object email = request.getSession().getAttribute(EMAIL);
            try {
                SecurityUser user = authenticate(email == null ? null : email.toString(), request.getParameter("code"));
                request.getSession().removeAttribute(EMAIL);
                return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
            } catch (RateLimitExceededException e) {
                throw new AuthenticationServiceException(e.getMessage(), e);
            }
        }
    }
}
