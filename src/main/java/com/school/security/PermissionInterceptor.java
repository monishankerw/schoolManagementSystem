package com.school.security;

import com.school.entity.enums.Permission;
import com.school.service.PermissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Refuses pages and API calls of an area that is switched off for the user's roles. It looks at the mapping that was
 * matched, not at the typed address, so no spelling of a URL gets around it. Role rules are checked before this.
 */
public class PermissionInterceptor implements HandlerInterceptor {

    private static final String PORTAL_API = "/api/portal/children";
    private static final Map<String, Permission> AREAS = new LinkedHashMap<>();

    static {
        for (Permission p : Permission.values()) {
            AREAS.put("/" + p.name().toLowerCase(java.util.Locale.ROOT), p);
        }
        AREAS.put("/results", Permission.EXAMS);
        AREAS.put("/payments", Permission.FEES);
    }

    private final PermissionService permissions;

    public PermissionInterceptor(PermissionService permissions) {
        this.permissions = permissions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (pattern != null && auth != null && auth.getPrincipal() instanceof SecurityUser user) {
            areaOf(pattern.toString()).filter(p -> !permissions.isAllowed(user, p)).ifPresent(p -> {
                throw new AccessDeniedException(p.getLabel() + ": switched off for your role.");
            });
        }
        return true;
    }

    /** E.g. /api/fees/{id}, /portal/fees and /api/portal/children/{studentId}/payments are all FEES. */
    static Optional<Permission> areaOf(String pattern) {
        String p = pattern;
        if (p.startsWith(PORTAL_API)) {
            p = p.substring(PORTAL_API.length()).replaceFirst("^/\\{[^}]+}", "");
        } else {
            p = p.replaceFirst("^/api(?=/)", "").replaceFirst("^/(portal|my)(?=/)", "");
        }
        for (Map.Entry<String, Permission> area : AREAS.entrySet()) {
            if (p.equals(area.getKey()) || p.startsWith(area.getKey() + "/")) {
                return Optional.of(area.getValue());
            }
        }
        return Optional.empty();
    }
}
