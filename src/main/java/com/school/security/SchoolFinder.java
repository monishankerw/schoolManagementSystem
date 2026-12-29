package com.school.security;

import com.school.exception.RateLimitExceededException;
import com.school.tenancy.SchoolDirectory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Finds the school of somebody who signs in without naming one, so that nobody has to know an institute code. Usernames
 * may repeat between schools; the password then decides. This only chooses the school: the usual sign-in with its checks
 * and locks follows. Works across schools on purpose, so it uses plain SQL. The columns ignore case on MySQL; a function
 * such as lower() around them would keep the index from being used.
 */
@Component
public class SchoolFinder {

    /** Each candidate costs one slow password check. With more of them the visitor has to name the school. */
    static final int MAX_CANDIDATES = 8;

    public enum Outcome { FOUND, UNKNOWN, PAUSED, CHOOSE }

    /** The school is set for FOUND; proven tells that the password was right and the account is open. */
    public record Result(Outcome outcome, SchoolDirectory.Info school, boolean proven) {
        private static final Result UNKNOWN = new Result(Outcome.UNKNOWN, null, false);
    }

    private record Candidate(Long schoolId, String password, boolean open) {
    }

    private final JdbcTemplate jdbc;
    private final SchoolDirectory schools;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;

    public SchoolFinder(JdbcTemplate jdbc, SchoolDirectory schools, PasswordEncoder passwordEncoder, RateLimiter rateLimiter) {
        this.jdbc = jdbc;
        this.schools = schools;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
    }

    /** @param remembered the school this browser used last, or null; decides when several fit */
    public Result find(String username, String password, Long remembered, String clientIp) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty() || name.length() > 60 || password == null || password.isEmpty()) {
            return Result.UNKNOWN;
        }
        List<Candidate> all = jdbc.query("select school_id, password, enabled, locked_until from users where username = ? "
                + "order by id limit " + (MAX_CANDIDATES + 1), (rs, i) -> new Candidate(rs.getLong(1), rs.getString(2), rs.getBoolean(3)
                && (rs.getTimestamp(4) == null || rs.getTimestamp(4).toLocalDateTime().isBefore(java.time.LocalDateTime.now()))), name);
        if (all.isEmpty()) {
            return Result.UNKNOWN;
        }
        if (all.size() == 1 && active(all.get(0))) {
            return found(all.get(0), false);   // wrong passwords are counted and locked by the usual sign-in
        }
        if (all.size() > MAX_CANDIDATES) {
            return new Result(Outcome.CHOOSE, null, false);
        }
        // Wrong passwords here belong to no single account, so they are limited by name instead of locking them all.
        try {
            rateLimiter.check("find-school:" + clientIp + ":" + name, 10, Duration.ofMinutes(15), "Too many attempts.");
            rateLimiter.check("find-school:" + name, 30, Duration.ofMinutes(15), "Too many attempts.");
        } catch (RateLimitExceededException e) {
            return Result.UNKNOWN;
        }
        List<Candidate> right = all.stream().filter(c -> passwordEncoder.matches(password, c.password())).toList();
        List<Candidate> open = right.stream().filter(this::active).toList();
        if (open.size() == 1) {
            return found(open.get(0), open.get(0).open());
        }
        if (open.size() > 1) {
            return open.stream().filter(c -> c.schoolId().equals(remembered)).findFirst().map(c -> found(c, c.open()))
                    .orElseGet(() -> new Result(Outcome.CHOOSE, null, false));
        }
        return right.isEmpty() ? Result.UNKNOWN : new Result(Outcome.PAUSED, null, false);
    }

    /** Schools where this person can ask for a new password: every one with this email, or the only one with this username. */
    public List<Long> schoolsToReset(String usernameOrEmail) {
        String id = usernameOrEmail == null ? "" : usernameOrEmail.trim().toLowerCase(Locale.ROOT);
        if (id.isEmpty() || id.length() > 150) {
            return List.of();
        }
        List<Long> byEmail = jdbc.queryForList("select distinct school_id from users where email = ? order by school_id limit 5", Long.class, id);
        List<Long> found = !byEmail.isEmpty() ? byEmail
                : jdbc.queryForList("select school_id from users where username = ? limit 2", Long.class, id);
        return byEmail.isEmpty() && found.size() > 1 ? List.of()
                : found.stream().filter(s -> schools.byId(s).filter(SchoolDirectory.Info::active).isPresent()).toList();
    }

    private boolean active(Candidate c) {
        return schools.byId(c.schoolId()).filter(SchoolDirectory.Info::active).isPresent();
    }

    private Result found(Candidate c, boolean proven) {
        return new Result(Outcome.FOUND, schools.byId(c.schoolId()).orElseThrow(), proven);
    }
}
