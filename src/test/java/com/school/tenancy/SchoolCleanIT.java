package com.school.tenancy;

import com.school.security.CustomUserDetailsService;
import com.school.security.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The administrator deletes the records of one school. Has a database of its own, because it really deletes the sample data. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:school_clean;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SchoolCleanIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CustomUserDetailsService accounts;
    @Autowired SchoolDirectory schools;
    @Autowired RateLimiter rateLimiter;
    @Autowired PlatformTransactionManager transactions;
    @Value("${app.super-admin.password}") String password;
    @Value("${app.bootstrap.admin-password}") String ownerPassword;

    private long school;
    private RequestPostProcessor administrator;

    @BeforeEach
    void find() {
        rateLimiter.reset();
        school = schools.byCode("SSPS").orElseThrow().id();
        administrator = user(SchoolScope.call(schools.platform().id(), () -> accounts.loadUserByUsername("superadmin")));
    }

    private ResultActions clean(RequestPostProcessor who, long id, String code, String password) throws Exception {
        return mvc.perform(post("/api/admin/schools/" + id + "/clean").with(who).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\",\"password\":\"" + password + "\"}"));
    }

    private Map<String, Long> rows(long schoolId) {
        Map<String, Long> rows = new HashMap<>();
        tables().forEach(t -> rows.put(t, jdbc.queryForObject("select count(*) from " + t + " where school_id = ?", Long.class, schoolId)));
        return rows;
    }

    private Set<String> tables() {
        return new HashSet<>(jdbc.queryForList("select lower(table_name) from information_schema.columns where lower(column_name) = 'school_id' "
                + "and lower(table_schema) = 'public'", String.class));
    }

    @Test
    void everyTableOfASchoolIsEitherCleanedOrKept() {
        Set<String> known = new HashSet<>(SchoolCleanService.CLEANED);
        known.addAll(SchoolCleanService.KEPT);
        known.addAll(SchoolCleanService.PARTLY);
        assertThat(known).isEqualTo(tables());
    }

    @Test
    @Order(Integer.MAX_VALUE)
    void deletesTheRecordsOfThisSchoolOnly() throws Exception {
        long other = jdbcSchoolWithAStudent();
        long student = jdbc.queryForObject("select min(id) from students where school_id = ?", Long.class, school);
        write("insert into leave_requests (school_id, student_id, leave_type, from_date, to_date, reason, status, created_at, version) "
                + "values (?, ?, 'SICK', current_date, current_date, 'x', 'PENDING', current_timestamp, 0)", school, student);
        write("insert into homework (school_id, section_id, subject_id, title, description, due_date, created_at, version) select ?, "
                + "min(s.id), (select min(id) from subjects where school_id = ?), 'x', 'x', current_date, current_timestamp, 0 from sections s "
                + "where s.school_id = ?", school, school, school);
        write("insert into documents (school_id, student_id, title, file_name, content_type, file_size, created_at, version) "
                + "values (?, ?, 'x', 'x.pdf', 'application/pdf', 1, current_timestamp, 0)", school, student);
        for (String slot : new String[]{"STUDENT_PHOTO", "USER_PHOTO", "LOGO"}) {
            photo(slot, slot.charAt(0) + "-key");
        }
        photo("USER_PHOTO", "owner-key");
        write("update users set photo_url = '/media/owner-key' where school_id = ? and username = 'admin'", school);
        Map<String, Long> before = rows(school);
        Map<String, Long> otherBefore = rows(other);

        String preview = mvc.perform(get("/api/admin/schools/" + school + "/clean").with(administrator)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(rows(school)).isEqualTo(before);
        String result = clean(administrator, school, "ssps", password).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.students").value(before.get("students"))).andReturn().getResponse().getContentAsString();
        assertThat(result).isEqualTo(preview);

        Map<String, Long> after = rows(school);
        SchoolCleanService.CLEANED.forEach(t -> assertThat(after.get(t)).as(t).isZero());
        SchoolCleanService.KEPT.forEach(t -> assertThat(after.get(t)).as(t).isEqualTo(before.get(t)));
        assertThat(jdbc.queryForList("select username from users where school_id = ?", String.class, school)).containsExactly("admin");
        assertThat(jdbc.queryForList("select public_key from media_files where school_id = ? and public_key like '%-key'", String.class, school))
                .containsExactlyInAnyOrder("L-key", "owner-key");
        assertThat(rows(other)).isEqualTo(otherBefore);
    }

    @Test
    void needsTheCodeAndTheAdministratorsPassword() throws Exception {
        Map<String, Long> before = rows(school);
        clean(administrator, school, "WRONG", password).andExpect(status().is4xxClientError());
        clean(administrator, school, "SSPS", "wrong").andExpect(status().is4xxClientError());
        clean(administrator, school, "SSPS", ownerPassword).andExpect(status().is4xxClientError());
        clean(administrator, schools.platform().id(), "PLATFORM", password).andExpect(status().is4xxClientError());
        assertThat(rows(school)).isEqualTo(before);
        for (int i = 0; i < 3; i++) {
            clean(administrator, school, "SSPS", "wrong");
        }
        clean(administrator, school, "SSPS", password).andExpect(status().isTooManyRequests());
        assertThat(rows(school)).isEqualTo(before);
    }

    @Test
    void nobodyElseMayCleanOrLook() throws Exception {
        for (String who : new String[]{"admin", "principal", "teacher", "student"}) {
            RequestPostProcessor as = user(SchoolScope.call(school, () -> accounts.loadUserByUsername(who)));
            clean(as, school, "SSPS", ownerPassword).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/schools/" + school + "/clean").with(as)).andExpect(status().isForbidden());
        }
    }

    private void write(String sql, Object... args) {
        new TransactionTemplate(transactions).executeWithoutResult(tx -> jdbc.update(sql, args));
    }

    private void photo(String slot, String key) {
        write("insert into media_files (school_id, public_key, slot, original_name, content_type, size_bytes, sha256, sort_order, active, "
                + "created_at, version) values (?, ?, ?, 'x', 'image/png', 1, 'x', 0, true, current_timestamp, 0)", school, key, slot);
    }

    private long jdbcSchoolWithAStudent() {
        write("insert into schools (name, code, institution_type, active, platform, created_at, version) "
                + "values ('Other', 'CLEAN-O', 'SCHOOL', true, false, current_timestamp, 0)");
        long id = jdbc.queryForObject("select id from schools where code = 'CLEAN-O'", Long.class);
        write("insert into notices (school_id, title, content, audience, publish_date, created_at, version) "
                + "select ?, title, content, audience, publish_date, created_at, 0 from notices where school_id = ?", id, school);
        write("insert into users (school_id, username, password, full_name, enabled, created_at, version) "
                + "values (?, 'principal', 'x', 'Other', true, current_timestamp, 0)", id);
        return id;
    }
}
