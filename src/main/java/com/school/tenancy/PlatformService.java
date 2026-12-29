package com.school.tenancy;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import com.school.entity.enums.InstitutionType;
import com.school.dto.SchoolRegistrationForm;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.security.PasswordPolicy;
import com.school.service.AuditService;
import com.school.utility.ReferenceGenerator;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The administrator's view across schools: only names, counts, status and the audit trail, never the schools'
 * own records (for those the administrator opens one school, see SchoolVisitController). It works across schools on purpose, so it uses plain SQL that names the school in every statement.
 */
@Service
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformService {

    /** One line of the schools page. A class with getters because JSP pages read it. */
    public static class Row {
        private final Long id;
        private final InstitutionType type;
        private final String name;
        private final String code;
        private final String place;
        private final boolean active;
        private final boolean blocked;
        private final String statusNote;
        private final long students;
        private final long users;
        private final String plan;

        Row(Long id, InstitutionType type, String name, String code, String place, boolean active, boolean blocked, String statusNote,
            long students, long users, String plan) {
            this.blocked = blocked;
            this.statusNote = statusNote;
            this.id = id;
            this.type = type;
            this.name = name;
            this.code = code;
            this.place = place;
            this.active = active;
            this.students = students;
            this.users = users;
            this.plan = plan;
        }

        public Long getId() { return id; }
        public InstitutionType getType() { return type; }
        public String getName() { return name; }
        public String getCode() { return code; }
        public String getPlace() { return place; }
        public boolean isActive() { return active; }
        public boolean isBlocked() { return blocked; }
        public String getStatusNote() { return statusNote; }
        public long getStudents() { return students; }
        public long getUsers() { return users; }
        public String getPlan() { return plan; }
    }

    /** Places and active students of one type, for the summary above the list. */
    public static class Total {
        private final InstitutionType type;
        private final long places;
        private final long students;

        Total(InstitutionType type, long places, long students) {
            this.type = type;
            this.places = places;
            this.students = students;
        }

        public InstitutionType getType() { return type; }
        public long getPlaces() { return places; }
        public long getStudents() { return students; }
    }

    public static List<Total> totals(List<Row> rows) {
        return java.util.Arrays.stream(InstitutionType.values()).map(t -> {
            List<Row> same = rows.stream().filter(row -> row.getType() == t).toList();
            return new Total(t, same.size(), same.stream().mapToLong(Row::getStudents).sum());
        }).toList();
    }

    /** The password is null when the administrator typed it. */
    public record NewSchool(String code, String adminUsername, String temporaryPassword, Long schoolId, Long ownerId) {
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final SchoolDirectory schools;
    private final AuditService auditService;

    public PlatformService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, SchoolDirectory schools, AuditService auditService) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.schools = schools;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Row> list() {
        Map<Long, Long> students = counts("select school_id, count(*) from students where status = 'ACTIVE' group by school_id");
        Map<Long, Long> users = counts("select school_id, count(*) from users where enabled = true group by school_id");
        return jdbc.query("select s.id, s.institution_type, s.name, s.code, s.city, s.state, s.active, s.blocked, s.status_note, sub.plan, sub.logins_used, "
                + "sub.trial_login_limit, sub.expires_at from schools s left join subscriptions sub on sub.school_id = s.id "
                + "where s.platform = false order by s.name, s.id", (rs, i) -> {
            Long id = rs.getLong("id");
            String plan = rs.getString("plan");
            Timestamp expires = rs.getTimestamp("expires_at");
            String text = plan == null ? "Trial not started"
                    : "TRIAL".equals(plan) ? "Trial, " + rs.getInt("logins_used") + " of " + rs.getInt("trial_login_limit") + " logins"
                    : plan.charAt(0) + plan.substring(1).toLowerCase(Locale.ROOT)
                            + (expires == null ? "" : " until " + expires.toLocalDateTime().toLocalDate());
            String place = java.util.stream.Stream.of(rs.getString("city"), rs.getString("state"))
                    .filter(StringUtils::hasText).collect(Collectors.joining(", "));
            return new Row(id, InstitutionType.valueOf(rs.getString("institution_type")), rs.getString("name"), rs.getString("code"), place, rs.getBoolean("active"),
                    rs.getBoolean("blocked"), rs.getString("status_note"),
                    students.getOrDefault(id, 0L), users.getOrDefault(id, 0L), text);
        });
    }

    private Map<Long, Long> counts(String sql) {
        return jdbc.query(sql, (rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** Creates the school with its academic year, the usual classes of its type and the first owner, or nothing at all. */
    @Transactional
    public NewSchool add(SchoolRegistrationForm form) {
        String code = StringUtils.hasText(form.getCode()) ? form.getCode().trim().toUpperCase(Locale.ROOT) : freeCode(form.getName());
        Integer taken = jdbc.queryForObject("select count(*) from schools where upper(code) = ?", Integer.class, code);
        if (taken != null && taken > 0) {
            throw new DuplicateResourceException("Institute code '" + code + "' is already used.");
        }
        boolean chosen = StringUtils.hasText(form.getAdminPassword());
        String password = chosen ? form.getAdminPassword() : ReferenceGenerator.randomPassword(10);
        PasswordPolicy.require(password);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        try {
            Long schoolId = insert("insert into schools (institution_type, name, code, board, city, state, pincode, phone, email, "
                            + "principal_name, active, platform, created_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, ?, null, true, false, ?, 0)",
                    form.getType().name(), form.getName().trim(), code, trim(form.getBoard()), trim(form.getCity()), trim(form.getState()),
                    trim(form.getPincode()), trim(form.getPhone()), trim(form.getEmail()), now);
            LocalDate today = LocalDate.now();
            int start = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;   // April to March
            insert("insert into academic_years (school_id, name, start_date, end_date, is_current, created_at, version) "
                            + "values (?, ?, ?, ?, true, ?, 0)", schoolId, String.format("%d-%02d", start, (start + 1) % 100),
                    Date.valueOf(LocalDate.of(start, 4, 1)), Date.valueOf(LocalDate.of(start + 1, 3, 31)), now);
            String[][] classes = form.getType().startingClasses();
            for (int level = 0; level < classes.length; level++) {
                Long classId = insert("insert into classes (school_id, name, numeric_level, description, created_at, version) "
                        + "values (?, ?, ?, ?, ?, 0)", schoolId, classes[level][0], level, classes[level][1], now);
                // Students are admitted to a section, so every class starts with one.
                for (String section : form.getType().startingSections()) {
                    insert("insert into sections (school_id, name, class_id, capacity, created_at, version) "
                            + "values (?, ?, ?, 40, ?, 0)", schoolId, section, classId, now);
                }
            }
            String username = form.getAdminUsername().trim();
            Long userId = insert("insert into users (school_id, username, password, full_name, email, enabled, "
                            + "email_verified, must_change_password, created_at, version) values (?, ?, ?, ?, ?, true, false, true, ?, 0)",
                    schoolId, username, passwordEncoder.encode(password), form.getAdminName().trim(), trim(form.getAdminEmail()), now);
            jdbc.update("insert into user_roles (user_id, role_id) select ?, id from roles where name = ?",
                    userId, RoleName.OWNER.authority());
            schools.invalidate();
            auditService.log("CREATE", "School", null, "Added " + form.getType().getLabel().toLowerCase(Locale.ROOT) + " " + form.getName().trim() + " (" + code + ")");
            return new NewSchool(code, username, chosen ? null : password, schoolId, userId);
        } catch (DuplicateKeyException e) {
            throw new DuplicateResourceException("Institute code '" + code + "' is already used.");
        }
    }

    /**
     * For {@link com.school.service.OwnerSignupService} only, after the emailed code was right: the visitor is nobody yet,
     * so this one method is open. Everything else here stays with the administrator.
     */
    @PreAuthorize("permitAll()")
    @Transactional
    public NewSchool addForOwner(SchoolRegistrationForm form, String passwordHash, boolean emailVerified) {
        NewSchool school = add(form);
        jdbc.update("update users set password = ?, must_change_password = false, email_verified = ? where id = ? and school_id = ?",
                passwordHash, emailVerified, school.ownerId(), school.schoolId());
        return school;
    }

    /** Initials, e.g. DPSP for "Delhi Public School, Pune", with a number when they are taken. */
    private String freeCode(String name) {
        StringBuilder initials = new StringBuilder();
        for (String word : name.toUpperCase(Locale.ROOT).split("[^A-Z0-9]+")) {
            if (!word.isEmpty() && initials.length() < 10) {
                initials.append(word.charAt(0));
            }
        }
        String letters = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        String base = initials.length() >= 3 ? initials.toString() : letters.length() >= 3 ? letters.substring(0, Math.min(8, letters.length())) : "SCHOOL";
        List<String> taken = jdbc.queryForList("select upper(code) from schools", String.class);
        String code = base;
        for (int n = 2; taken.contains(code); n++) {
            code = base + n;
        }
        return code;
    }

    /**
     * ACTIVE, INACTIVE (e.g. a break) or BLOCKED (e.g. a breach of the rules; needs a reason). Without access everybody of
     * the school is signed out at their next click (within a minute on other servers). Data stays.
     */
    public enum Access { ACTIVE, INACTIVE, BLOCKED }

    @Transactional
    public void setAccess(Long id, Access access, String reason) {
        String note = trim(reason);
        if (access == Access.BLOCKED && note == null) {
            throw new BusinessException("Give a reason for blocking.");
        }
        if (note != null && note.length() > 255) {
            throw new BusinessException("The reason can have at most 255 characters.");
        }
        int n = jdbc.update("update schools set active = ?, blocked = ?, status_note = ?, version = version + 1 "
                + "where id = ? and platform = false", access == Access.ACTIVE, access == Access.BLOCKED,
                access == Access.ACTIVE ? null : note, id);
        if (n != 1) {
            throw new BusinessException("Institute not found.");
        }
        schools.invalidate();
        auditService.log(switch (access) {
            case ACTIVE -> "RESUME";
            case INACTIVE -> "PAUSE";
            case BLOCKED -> "BLOCK";
        }, "School", id, "Access of " + schools.byId(id).map(SchoolDirectory.Info::code).orElse("") + ": " + access
                + (note == null ? "" : " (" + note + ")"));
    }

    /** One line of the audit trail of all schools. A class with getters because JSP pages read it. */
    public static class Activity {
        private final LocalDateTime at;
        private final String school;
        private final String username;
        private final String action;
        private final String entity;
        private final String details;
        private final String ip;

        Activity(LocalDateTime at, String school, String username, String action, String entity, String details, String ip) {
            this.at = at;
            this.school = school;
            this.username = username;
            this.action = action;
            this.entity = entity;
            this.details = details;
            this.ip = ip;
        }

        public LocalDateTime getAt() { return at; }
        public String getSchool() { return school; }
        public String getUsername() { return username; }
        public String getAction() { return action; }
        public String getEntity() { return entity; }
        public String getDetails() { return details; }
        public String getIp() { return ip; }
    }

    /** Who did what, newest first, in one school or in all of them (including the administrator's own actions). */
    @Transactional(readOnly = true)
    public Page<Activity> activity(Long schoolId, String q, Pageable page) {
        StringBuilder where = new StringBuilder(" where 1 = 1");
        List<Object> args = new java.util.ArrayList<>();
        if (schoolId != null) {
            where.append(" and a.school_id = ?");
            args.add(schoolId);
        }
        if (StringUtils.hasText(q)) {
            where.append(" and (lower(a.username) like ? or lower(a.action) like ? or lower(a.entity_name) like ?)");
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            args.addAll(List.of(like, like, like));
        }
        Long total = jdbc.queryForObject("select count(*) from audit_logs a" + where, Long.class, args.toArray());
        args.add(page.getPageSize());
        args.add(page.getOffset());
        List<Activity> rows = jdbc.query("select a.created_at, s.name, s.platform, a.username, a.action, a.entity_name, a.details, "
                + "a.ip_address from audit_logs a join schools s on s.id = a.school_id" + where + " order by a.id desc limit ? offset ?",
                (rs, i) -> new Activity(rs.getTimestamp(1).toLocalDateTime(), rs.getBoolean(3) ? "Administration" : rs.getString(2),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)), args.toArray());
        return new PageImpl<>(rows, page, total == null ? 0 : total);
    }

    private Long insert(String sql, Object... values) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            return ps;
        }, key);
        return key.getKey().longValue();
    }

    private static String trim(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
