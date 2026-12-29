package com.school.tenancy;

import com.school.entity.User;
import com.school.exception.BusinessException;
import com.school.security.CurrentUserService;
import com.school.security.RateLimiter;
import com.school.security.UserSessions;
import com.school.service.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deletes the records of one school for good, for example after a trial with test data. The school itself stays, with its
 * owners, settings, branding, subscription, academic years, classes, sections, subjects, fee structure and audit trail.
 * Plain SQL that names the school in every statement, see {@link PlatformService}.
 */
@Service
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SchoolCleanService {

    /** Children before parents: not every foreign key deletes along. */
    static final List<String> CLEANED = List.of("document_contents", "documents", "homework", "leave_requests", "marks", "results",
            "exams", "student_attendance", "teacher_attendance", "timetables", "fee_receipts", "fee_payments", "salary_payments",
            "salary_structure", "book_issues", "books", "student_transport", "routes", "vehicles", "admissions", "students", "parents",
            "teachers", "employees", "notices", "notifications", "registration_requests", "email_attachments", "email_notifications",
            "otp_codes");

    /** Stays completely. A test makes sure that every table of a school is in one of the lists. */
    static final List<String> KEPT = List.of("academic_years", "classes", "sections", "subjects", "fee_structure", "school_settings",
            "email_settings", "email_templates", "subscriptions", "subscription_licenses", "audit_logs");

    /** Logins other than owners' (with their password links), and photos nobody uses any more. */
    static final List<String> PARTLY = List.of("users", "password_reset_tokens", "media_files");

    private static final String NOT_OWNERS = " from users where school_id = ? and id not in (select ur.user_id from user_roles ur "
            + "join roles r on r.id = ur.role_id where r.name = 'ROLE_OWNER')";
    private static final String UNUSED_PHOTOS = " from media_files where school_id = ? and slot in ('STUDENT_PHOTO', 'USER_PHOTO')";

    private final JdbcTemplate jdbc;
    private final SchoolDirectory schools;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUser;
    private final RateLimiter rateLimiter;
    private final UserSessions sessions;
    private final AuditService audit;

    public SchoolCleanService(JdbcTemplate jdbc, SchoolDirectory schools, PasswordEncoder passwordEncoder, CurrentUserService currentUser,
                              RateLimiter rateLimiter, UserSessions sessions, AuditService audit) {
        this.jdbc = jdbc;
        this.schools = schools;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.rateLimiter = rateLimiter;
        this.sessions = sessions;
        this.audit = audit;
    }

    /** Rows per table; tables without rows are left out. */
    public record Summary(String code, String name, long total, Map<String, Long> rows) {
    }

    /** What {@link #clean} would delete. Changes nothing. */
    @Transactional(readOnly = true)
    public Summary preview(Long schoolId) {
        SchoolDirectory.Info school = school(schoolId);
        Map<String, Long> rows = new LinkedHashMap<>();
        CLEANED.forEach(table -> put(rows, table, count("select count(*) from " + table + " where school_id = ?", schoolId)));
        put(rows, "users", count("select count(*)" + NOT_OWNERS, schoolId));
        put(rows, "media_files", count("select count(*)" + UNUSED_PHOTOS + notUsedByOwners(), schoolId, schoolId));
        return summary(school, rows);
    }

    /** Everything or nothing. The code and the administrator's own password protect against a wrong click or an open browser. */
    @Transactional
    public Summary clean(Long schoolId, String code, String password) {
        SchoolDirectory.Info school = school(schoolId);
        if (code == null || !school.code().equalsIgnoreCase(code.trim())) {
            throw new BusinessException("The institute code does not match this school.");
        }
        User administrator = currentUser.requireCurrentUser();
        rateLimiter.check("clean-school:" + administrator.getId(), 5, Duration.ofMinutes(15), "Too many attempts. Try again later.");
        if (password == null || !passwordEncoder.matches(password, administrator.getPassword())) {
            throw new BusinessException("Your password is not correct.");
        }
        List<Long> logins = jdbc.queryForList("select id" + NOT_OWNERS, Long.class, schoolId);
        Map<String, Long> rows = new LinkedHashMap<>();
        CLEANED.forEach(table -> put(rows, table, jdbc.update("delete from " + table + " where school_id = ?", schoolId)));
        put(rows, "users", jdbc.update("delete" + NOT_OWNERS, schoolId));
        put(rows, "media_files", jdbc.update("delete" + UNUSED_PHOTOS + notUsedByOwners(), schoolId, schoolId));
        Summary summary = summary(school, rows);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                logins.forEach(sessions::end);
                audit.log("CLEAN", "School", schoolId, "Deleted " + summary.total() + " records of " + school.code() + ": " + rows);
            }
        });
        return summary;
    }

    /** The other logins are gone by now, so only owners' photos are left in users. */
    private static String notUsedByOwners() {
        return " and not exists (select 1 from users u join user_roles ur on ur.user_id = u.id join roles r on r.id = ur.role_id "
                + "where u.school_id = ? and r.name = 'ROLE_OWNER' and u.photo_url like concat('%', media_files.public_key, '%'))";
    }

    private SchoolDirectory.Info school(Long id) {
        return schools.byId(id).filter(s -> !s.platform()).orElseThrow(() -> new BusinessException("Institute not found."));
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static void put(Map<String, Long> rows, String table, long n) {
        if (n > 0) {
            rows.put(table, n);
        }
    }

    private static Summary summary(SchoolDirectory.Info school, Map<String, Long> rows) {
        return new Summary(school.code(), school.name(), rows.values().stream().mapToLong(Long::longValue).sum(), rows);
    }
}
