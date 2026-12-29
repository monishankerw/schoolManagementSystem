package com.school.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sign-in of the browser pages through the API: {@code POST /api/auth/session} with {@code {"username", "password"}},
 * the school in {@code X-School-Code} and the CSRF header. It runs through the same form-login filter as /login, so
 * session renewal, the limit of sessions and the trial rules are the same; only the input and the answers are JSON.
 * The answer is {@code {"redirect": "/dashboard"}} and the usual HttpOnly session cookie: no token reaches the page.
 * Programs use /api/auth/login, which returns tokens and no session.
 */
public final class ApiSignIn {

    public static final String PATH = "/api/auth/session";
    private static final int MAX_BODY = 4096;
    private static final ObjectMapper JSON = new ObjectMapper();

    private ApiSignIn() {
    }

    public static boolean matches(HttpServletRequest request) {
        return "POST".equals(request.getMethod()) && (request.getContextPath() + PATH).equals(request.getRequestURI());
    }

    /** Gives the JSON fields to the form-login filter, which reads parameters. */
    public static class BodyFilter extends OncePerRequestFilter {

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            return !matches(request);
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            byte[] body = request.getInputStream().readNBytes(MAX_BODY + 1);
            JsonNode json = null;
            try {
                json = body.length > MAX_BODY ? null : JSON.readTree(body);
            } catch (JsonProcessingException e) {
                // answered below; the body holds a password and must not be logged
            }
            String username = text(json, "username", 60);
            String password = text(json, "password", 72);
            if (username == null || password == null) {
                answer(response, 400, Map.of("message", "Enter your username and password."));
                return;
            }
            Map<String, String> fields = Map.of("username", username.trim(), "password", password);
            chain.doFilter(new HttpServletRequestWrapper(request) {
                @Override
                public String getParameter(String name) {
                    return fields.getOrDefault(name, super.getParameter(name));
                }
            }, response);
        }

        private static String text(JsonNode json, String field, int max) {
            JsonNode v = json == null ? null : json.get(field);
            return v == null || !v.isTextual() || v.asText().isBlank() || v.asText().length() > max ? null : v.asText();
        }
    }

    /** Where a redirect would go is told in the answer; being sent back to the sign-in page is a refusal. */
    public static class Redirects extends DefaultRedirectStrategy {
        @Override
        public void sendRedirect(HttpServletRequest request, HttpServletResponse response, String url) throws IOException {
            if (!matches(request)) {
                super.sendRedirect(request, response, url);
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>();
            boolean refused = url.startsWith("/login");
            if (refused) {
                body.put("message", "The free trial has ended. Please ask the school office to activate a subscription.");
            }
            body.put("redirect", calculateRedirectUrl(request.getContextPath(), url));
            answer(response, refused ? 403 : 200, body);
        }
    }

    public static class Failure extends SimpleUrlAuthenticationFailureHandler {
        public Failure() {
            super("/login?error");
        }

        @Override
        public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                            AuthenticationException exception) throws IOException, ServletException {
            if (matches(request)) {
                // One message for every reason: it must not reveal which usernames or schools exist.
                answer(response, 401, Map.of("message",
                        "Wrong username or password, or the account is disabled or locked."));
                return;
            }
            super.onAuthenticationFailure(request, response, exception);
        }
    }

    /** Refused before the password is checked by the usual sign-in: the page opens {@code url}. */
    public static void sendBack(HttpServletRequest request, HttpServletResponse response, int status, String url, String message)
            throws IOException {
        if (matches(request)) {
            answer(response, status, Map.of("code", "OPEN_PAGE", "message", message, "redirect", request.getContextPath() + url));
        } else {
            response.sendRedirect(request.getContextPath() + url);
        }
    }

    /** A sign-in page left open too long has an old CSRF token. */
    public static class Denied extends AccessDeniedHandlerImpl {
        public Denied() {
            setErrorPage("/access-denied");
        }

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
                throws IOException, ServletException {
            if (matches(request)) {
                answer(response, 403, Map.of("code", "PAGE_EXPIRED", "message", "This page expired. Please sign in again."));
                return;
            }
            super.handle(request, response, e);
        }
    }

    private static void answer(HttpServletResponse response, int status, Map<String, ?> body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        JSON.writeValue(response.getOutputStream(), body);
    }
}
