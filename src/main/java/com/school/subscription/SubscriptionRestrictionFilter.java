package com.school.subscription;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * An owner who signed in after the trial ended may only use the Subscription page (to activate a key) and
 * sign out. Runs after Spring Security; other users never reach this state because their login is refused.
 */
@Component
public class SubscriptionRestrictionFilter extends OncePerRequestFilter {

    public static final String RESTRICTED = "subscription.restricted";

    private static final List<String> ALLOWED_PREFIXES = List.of("/subscription", "/api/subscription", "/logout",
            "/login", "/css/", "/js/", "/images/", "/media/", "/error", "/favicon", "/access-denied", "/guide/");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && Boolean.TRUE.equals(session.getAttribute(RESTRICTED))) {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            boolean allowed = ALLOWED_PREFIXES.stream().anyMatch(path::startsWith);
            if (!allowed) {
                if (path.startsWith("/api/")) {
                    response.setStatus(402);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"status\":402,\"error\":\"Payment Required\","
                            + "\"message\":\"Activate a subscription to continue.\"}");
                } else {
                    response.sendRedirect(request.getContextPath() + "/subscription");
                }
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
