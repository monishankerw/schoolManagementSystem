package com.school.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.Set;

/**
 * Decides when an API request needs a CSRF token. CSRF attacks only work through cookies the browser attaches
 * automatically, so the token is required exactly when a state-changing request carries the session cookie and is
 * not authenticated with a bearer token. JWT clients (mobile apps, integrations) are unaffected; the JSP pages send
 * the token from the page's {@code <meta name="_csrf">} in the X-CSRF-TOKEN header.
 */
public class SessionCookieCsrfMatcher implements RequestMatcher {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    private final String sessionCookieName;

    public SessionCookieCsrfMatcher(String sessionCookieName) {
        this.sessionCookieName = sessionCookieName;
    }

    @Override
    public boolean matches(HttpServletRequest request) {
        if (SAFE_METHODS.contains(request.getMethod())) {
            return false;
        }
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie c : cookies) {
            if (sessionCookieName.equals(c.getName())) {
                return true;
            }
        }
        return false;
    }
}
