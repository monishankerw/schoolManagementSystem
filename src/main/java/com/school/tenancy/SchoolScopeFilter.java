package com.school.tenancy;

import com.school.config.AppProperties;
import com.school.security.SecurityUser;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Decides which school a request belongs to, before anything reads the database.
 * <ol>
 *   <li>Signed in: always the school of the account, or the one the administrator has opened. Nothing in the request can change
 *   it.</li>
 *   <li>Otherwise the school code given with {@code ?school=}, the sign-in form or the {@code X-School-Code} header,
 *   then the one remembered from last time.</li>
 *   <li>Otherwise the only school, if the installation has just one.</li>
 * </ol>
 * For bearer tokens {@link com.school.security.JwtUserAuthenticationConverter} sets the school of the token.
 */
public class SchoolScopeFilter implements Filter {

    public static final String PARAMETER = "school";
    public static final String HEADER = "X-School-Code";
    public static final String COOKIE = "SCHOOL";

    private static final List<String> NEED_SCHOOL = List.of("/register", "/reset-password", "/login/otp",
            "/school/", "/api/auth/login/otp");

    /** Pages that {@code /login?chooseSchool=} may lead to. */
    public static final List<String> NEXT = List.of("/register", "/register/request", "/login/otp");

    private final SchoolDirectory schools;
    private final AppProperties.Registration registration;

    public SchoolScopeFilter(SchoolDirectory schools, AppProperties.Registration registration) {
        this.schools = schools;
        this.registration = registration;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        Long before = SchoolScope.get();
        try {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof SecurityUser user) {
                if (schools.byId(user.getSchoolId()).filter(s -> s.active() || user.isVisiting()).isEmpty()) {
                    new SecurityContextLogoutHandler().logout(request, response, auth);
                    paused(request, response, path);
                    return;
                }
                SchoolScope.set(user.getSchoolId());
            } else {
                Optional<SchoolDirectory.Info> school = schoolInPath(path).map(code -> {
                    Optional<SchoolDirectory.Info> s = schools.byCode(code);
                    s.ifPresent(found -> remember(request, response, found.code()));
                    return s;
                }).orElseGet(() -> visitorSchool(request, response));
                if (school.isPresent() && !school.get().active()) {
                    if ("POST".equals(request.getMethod()) || path.startsWith("/api/")) {
                        paused(request, response, path);
                        return;
                    }
                    school = Optional.empty();
                }
                if (path.startsWith("/register")) {
                    school = school.filter(s -> !s.platform());   // nobody registers with the administrator
                }
                if (school.isEmpty() && NEED_SCHOOL.stream().anyMatch(path::startsWith) && !closed(path)) {
                    if (path.startsWith("/api/")) {
                        json(response, 400, "Bad Request", "Send the institute code in the " + HEADER + " header.");
                    } else {
                        response.sendRedirect(request.getContextPath() + "/login?chooseSchool" + next(path)
                                + (given(request) == null ? "" : "&unknown"));
                    }
                    return;
                }
                SchoolScope.set(school.map(SchoolDirectory.Info::id).orElse(null));
            }
            chain.doFilter(req, res);
        } finally {
            SchoolScope.set(before);
        }
    }

    /** A closed Register page leads to the sign-in page; asking for the school first would be pointless. */
    private boolean closed(String path) {
        return path.startsWith("/register/school")   // creates a school instead of belonging to one
                || path.startsWith("/register") && !registration.isEnabled() && !registration.isRequestsEnabled();
    }

    /** After choosing the school the visitor goes on to the page they wanted. Only these, never an address from outside. */
    private static String next(String path) {
        return NEXT.contains(path) ? "=" + path : "";
    }

    /** /school/{code}/login is a school's own sign-in address, /admin/login the administrator's. */
    private Optional<String> schoolInPath(String path) {
        if (path.equals("/admin/login")) {
            return Optional.of(schools.platform().code());
        }
        String[] parts = path.split("/");
        return parts.length == 4 && parts[1].equals("school") && parts[3].equals("login")
                ? Optional.of(org.springframework.web.util.UriUtils.decode(parts[2], java.nio.charset.StandardCharsets.UTF_8))
                : Optional.empty();
    }

    private static void json(HttpServletResponse response, int status, String error, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":" + status + ",\"error\":\"" + error + "\",\"message\":\"" + message + "\"}");
    }

    /** The code or name that the visitor or program sent, or null. */
    static String given(HttpServletRequest request) {
        String given = request.getHeader(HEADER);
        if (given == null) {
            given = request.getParameter(PARAMETER);
        }
        return given == null || given.isBlank() ? null : given;
    }

    private Optional<SchoolDirectory.Info> visitorSchool(HttpServletRequest request, HttpServletResponse response) {
        String given = given(request);
        if (given != null) {
            Optional<SchoolDirectory.Info> school = schools.byCodeOrName(given);
            school.ifPresent(s -> remember(request, response, s.code()));
            return school;   // a wrong code must not silently open another school
        }
        return remembered(request).or(schools::onlySchool);
    }

    private Optional<SchoolDirectory.Info> remembered(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (COOKIE.equals(c.getName())) {
                    return schools.byCode(c.getValue());
                }
            }
        }
        return Optional.empty();
    }

    /** Only a convenience for the sign-in page: it holds the public school code and grants nothing. */
    static void remember(HttpServletRequest request, HttpServletResponse response, String code) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, code).httpOnly(true).sameSite("Lax")
                .secure(request.isSecure()).path(request.getContextPath() + "/").maxAge(Duration.ofDays(365)).build().toString());
    }

    private static void paused(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (path.startsWith("/api/")) {
            json(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden", "Access is paused.");
        } else {
            response.sendRedirect(request.getContextPath() + "/login?paused");
        }
    }
}
