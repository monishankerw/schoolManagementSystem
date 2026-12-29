package com.school.tenancy;

import com.school.utility.CachedValue;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** All schools by id and code, kept in memory for a minute: every request needs it to find its school. */
@Component
public class SchoolDirectory {

    public record Info(Long id, String code, String name, boolean active, boolean platform) {
    }

    private final JdbcTemplate jdbc;
    private final CachedValue<List<Info>> cached;

    public SchoolDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.cached = new CachedValue<>(Duration.ofSeconds(60), this::load);
    }

    private List<Info> load() {
        return jdbc.query("select id, code, name, active, platform from schools order by id", (rs, i) ->
                new Info(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getBoolean(5)));
    }

    public Optional<Info> byId(Long id) {
        return cached.get().stream().filter(s -> s.id().equals(id)).findFirst();
    }

    public Optional<Info> byCode(String code) {
        return code == null ? Optional.empty()
                : cached.get().stream().filter(s -> s.code().equalsIgnoreCase(code.trim())).findFirst();
    }

    /** People know the name of their school rather than its code. A name that several schools have finds none of them. */
    public Optional<Info> byCodeOrName(String text) {
        return byCode(text).or(() -> {
            String name = text == null ? "" : text.trim().replaceAll("\\s+", " ");
            List<Info> same = cached.get().stream().filter(s -> !s.platform() && s.name().trim().equalsIgnoreCase(name)).toList();
            return same.size() == 1 ? Optional.of(same.get(0)) : Optional.empty();
        });
    }

    /** Real schools that are not paused. */
    public List<Info> activeSchools() {
        return cached.get().stream().filter(s -> s.active() && !s.platform()).toList();
    }

    /** The only school of an installation that has just one: nobody has to type its code. */
    public Optional<Info> onlySchool() {
        List<Info> schools = cached.get().stream().filter(s -> !s.platform()).toList();
        return schools.size() == 1 ? Optional.of(schools.get(0)) : Optional.empty();
    }

    public Optional<Info> firstSchool() {
        return cached.get().stream().filter(s -> !s.platform()).findFirst();
    }

    public Info platform() {
        return cached.get().stream().filter(Info::platform).findFirst()
                .orElseThrow(() -> new IllegalStateException("The platform row is missing in schools"));
    }

    /** Read directly: it decides whether first-run setup is open. */
    public boolean anySchoolUser() {
        Long n = jdbc.queryForObject("select count(*) from users u join schools s on s.id = u.school_id "
                + "where s.platform = false", Long.class);
        return n != null && n > 0;
    }

    /** Read directly: false until the administrator account is created at /setup/admin (or from APP_SUPER_ADMIN_PASSWORD). */
    public boolean superAdminExists() {
        Long n = jdbc.queryForObject("select count(*) from users u join schools s on s.id = u.school_id "
                + "where s.platform = true", Long.class);
        return n != null && n > 0;
    }

    public void invalidate() {
        cached.invalidate();
    }
}
