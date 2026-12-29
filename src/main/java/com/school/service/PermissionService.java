package com.school.service;

import com.school.entity.enums.Permission;
import com.school.entity.enums.RoleName;
import com.school.security.SecurityUser;
import com.school.utility.CachedValue;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which areas each role may use, for all schools (tables permissions and role_permissions). Read on every request, so
 * it is kept in memory for a minute; a change is seen at once here and within a minute on other servers.
 */
@Service
public class PermissionService {

    private final JdbcTemplate jdbc;
    private final AuditService auditService;
    private final CachedValue<Map<RoleName, Set<Permission>>> cached;

    public PermissionService(JdbcTemplate jdbc, AuditService auditService) {
        this.jdbc = jdbc;
        this.auditService = auditService;
        this.cached = new CachedValue<>(Duration.ofSeconds(60), this::load);
    }

    private Map<RoleName, Set<Permission>> load() {
        Map<RoleName, Set<Permission>> map = new EnumMap<>(RoleName.class);
        jdbc.query("select r.name, p.code from role_permissions rp join roles r on r.id = rp.role_id "
                + "join permissions p on p.id = rp.permission_id", rs -> {
            RoleName role = find(RoleName.values(), rs.getString(1).replaceFirst("^ROLE_", ""));
            Permission permission = find(Permission.values(), rs.getString(2));
            if (role != null && permission != null && permission.isAvailableTo(role)) {
                map.computeIfAbsent(role, r -> EnumSet.noneOf(Permission.class)).add(permission);
            }
        });
        return map;
    }

    private static <E extends Enum<E>> E find(E[] values, String name) {
        return Arrays.stream(values).filter(v -> v.name().equals(name)).findFirst().orElse(null);
    }

    /** The owner always has everything: otherwise nobody in the school could work with that area. */
    public boolean isAllowed(SecurityUser user, Permission permission) {
        if (user.hasRole("OWNER") || user.hasRole("SUPER_ADMIN")) {
            return true;
        }
        return cached.get().entrySet().stream()
                .anyMatch(e -> user.hasRole(e.getKey().name()) && e.getValue().contains(permission));
    }

    /** For pages: ${can.FEES}. */
    public Map<String, Boolean> forPages(SecurityUser user) {
        Map<String, Boolean> can = new LinkedHashMap<>();
        for (Permission p : Permission.values()) {
            can.put(p.name(), user != null && isAllowed(user, p));
        }
        return can;
    }

    public Set<Permission> of(RoleName role) {
        return cached.get().getOrDefault(role, Set.of());
    }

    /** Roles the administrator can adjust. */
    public static List<RoleName> adjustableRoles() {
        return Arrays.stream(RoleName.values()).filter(r -> Arrays.stream(Permission.values())
                .anyMatch(p -> p.isAvailableTo(r))).toList();
    }

    /** Replaces the permissions of every adjustable role. */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public void update(Map<RoleName, Set<Permission>> wanted) {
        for (RoleName role : adjustableRoles()) {
            Set<Permission> allowed = EnumSet.noneOf(Permission.class);
            wanted.getOrDefault(role, Set.of()).stream().filter(p -> p.isAvailableTo(role)).forEach(allowed::add);
            if (allowed.equals(of(role))) {
                continue;
            }
            jdbc.update("delete from role_permissions where role_id = (select id from roles where name = ?)", role.authority());
            for (Permission p : allowed) {
                jdbc.update("insert into role_permissions (role_id, permission_id) select r.id, p.id from roles r, permissions p "
                        + "where r.name = ? and p.code = ?", role.authority(), p.name());
            }
            auditService.log("UPDATE", "Role", null, role + " may use " + allowed);
        }
        cached.invalidate();
    }
}
