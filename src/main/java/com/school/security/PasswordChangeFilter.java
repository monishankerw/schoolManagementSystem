package com.school.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Somebody signed in with a temporary password can only choose their own password or sign out. */
public class PasswordChangeFilter extends OncePerRequestFilter {

    private static final String PAGE = "/profile/password";
    private static final List<String> OPEN = List.of("/css/", "/js/", "/images/", "/media/", "/favicon");
    private static final List<String> OPEN_EXACT = List.of(PAGE, "/logout", "/error", "/api/profile/password", "/api/auth/me");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (auth == null || !(auth.getPrincipal() instanceof SecurityUser user) || !user.isMustChangePassword()
                || OPEN_EXACT.contains(path) || OPEN.stream().anyMatch(path::startsWith)) {
            chain.doFilter(request, response);
            return;
        }
        if (path.startsWith("/api/")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"code\":\"PASSWORD_CHANGE_REQUIRED\","
                    + "\"message\":\"Change your temporary password first: PUT /api/profile/password.\"}");
        } else {
            response.sendRedirect(request.getContextPath() + PAGE + "?first");
        }
    }
}
