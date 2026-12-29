package com.school.tenancy;

import com.school.security.ApiSignIn;
import com.school.security.SchoolFinder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Before the form sign-in: when the visitor named no school, {@link SchoolFinder} finds it by username and password. */
public class SchoolFinderFilter extends OncePerRequestFilter {

    private final SchoolFinder finder;

    public SchoolFinderFilter(SchoolFinder finder) {
        this.finder = finder;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        boolean signIn = ApiSignIn.matches(request)
                || "POST".equals(request.getMethod()) && (request.getContextPath() + "/login").equals(request.getRequestURI());
        return !signIn || SchoolScopeFilter.given(request) != null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Long before = SchoolScope.get();
        SchoolFinder.Result result = finder.find(request.getParameter("username"), request.getParameter("password"), before, request.getRemoteAddr());
        switch (result.outcome()) {
            case PAUSED -> ApiSignIn.sendBack(request, response, 403, "/login?paused", "Access is paused. Please contact the office.");
            case CHOOSE -> ApiSignIn.sendBack(request, response, 409, "/login?chooseSchool", "Tell us your school first.");
            default -> {
                try {
                    if (result.school() != null) {
                        SchoolScope.set(result.school().id());
                        if (result.proven()) {
                            SchoolScopeFilter.remember(request, response, result.school().code());
                        }
                    }
                    chain.doFilter(request, response);
                } finally {
                    SchoolScope.set(before);
                }
            }
        }
    }
}
