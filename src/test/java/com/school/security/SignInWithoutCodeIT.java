package com.school.security;

import com.school.tenancy.SchoolDirectory;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Nobody has to know an institute code: not to sign in, to reset a password, to register, or to add a school. */
@SpringBootTest(properties = {"app.registration.requests-enabled=true", "spring.datasource.url=jdbc:h2:mem:no_code;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SignInWithoutCodeIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired SchoolDirectory schools;
    @Autowired PasswordEncoder encoder;
    @Autowired RateLimiter rateLimiter;
    @Value("${app.bootstrap.admin-password}") String firstPassword;
    @Value("${app.super-admin.password}") String administratorPassword;

    private void sql(String sql, Object... args) {
        tx.executeWithoutResult(s -> jdbc.update(sql, args));
        schools.invalidate();
    }

    private void owner(String code, String username, String password) {
        sql("insert into users (school_id, username, password, full_name, email, enabled, email_verified, must_change_password, created_at, version) "
                + "select id, ?, ?, 'Owner', ?, true, true, false, current_timestamp, 0 from schools where code = ?", username, encoder.encode(password),
                username + "@" + code.toLowerCase() + ".test", code);
        sql("insert into user_roles (user_id, role_id) select u.id, r.id from users u join schools s on s.id = u.school_id, roles r "
                + "where s.code = ? and u.username = ? and r.name = 'ROLE_OWNER'", code, username);
    }

    @BeforeEach
    void twoMoreSchools() {
        rateLimiter.reset();
        sql("delete from users where school_id in (select id from schools where code in ('HILL', 'LAKE'))");
        sql("delete from audit_logs where school_id in (select id from schools where code in ('HILL', 'LAKE'))");
        sql("delete from subscriptions where school_id in (select id from schools where code in ('HILL', 'LAKE'))");
        for (String[] s : new String[][]{{"HILL", "Hill View School"}, {"LAKE", "Lake Side College"}}) {
            if (schools.byCode(s[0]).isEmpty()) {
                sql("insert into schools (name, code, institution_type, active, platform, created_at, version) "
                        + "values (?, ?, 'SCHOOL', true, false, current_timestamp, 0)", s[1], s[0]);
            }
            sql("update schools set active = true where code = ?", s[0]);
        }
        owner("HILL", "admin", "Hill12345");      // the same username as in the first school
        owner("LAKE", "admin", "Lake12345");
        owner("LAKE", "meera", "Meera12345");
    }

    private ResultActions signIn(String username, String password, Cookie... cookies) throws Exception {
        var request = post("/login").with(csrf()).param("username", username).param("password", password);
        return mvc.perform(cookies.length == 0 ? request : request.cookie(cookies));
    }

    private void arrivesIn(ResultActions signIn, String school) throws Exception {
        var session = (MockHttpSession) signIn.andExpect(redirectedUrl("/dashboard")).andReturn().getRequest().getSession();
        var page = mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk()).andReturn().getModelAndView().getModel();
        assertThat(((com.school.entity.School) page.get("school")).getCode()).isEqualTo(school);
    }

    @Test
    void thePageDoesNotAskForACode() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(model().attribute("schoolName", ""));
        mvc.perform(get("/login?chooseSchool")).andExpect(status().isOk());
    }

    @Test
    void usernameAndPasswordFindTheSchool() throws Exception {
        arrivesIn(signIn("meera", "Meera12345"), "LAKE");
        arrivesIn(signIn("admin", "Hill12345"), "HILL");
        arrivesIn(signIn("ADMIN", "Lake12345", new Cookie("SCHOOL", "HILL")), "LAKE");   // another school was used here before
        arrivesIn(signIn("admin", firstPassword), "SSPS");
        signIn("superadmin", administratorPassword).andExpect(redirectedUrl("/admin/schools"));
        signIn("admin", "Wrong12345").andExpect(redirectedUrl("/login?error"));
        signIn("nobody", "Wrong12345").andExpect(redirectedUrl("/login?error"));
        // A named school is never left for another one.
        mvc.perform(post("/login").with(csrf()).param("school", "HILL").param("username", "admin").param("password", "Lake12345"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void theSameThroughTheApiOfThePage() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"%s\"}";
        mvc.perform(post("/api/auth/session").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(String.format(body, "Hill12345")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.redirect").value("/dashboard"));
        mvc.perform(post("/api/auth/session").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(String.format(body, "Wrong12345")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message", not(containsString("code"))));
    }

    @Test
    void theSameLoginInTwoSchoolsAsksForTheName() throws Exception {
        owner("HILL", "twin", "Twin12345");
        owner("LAKE", "twin", "Twin12345");
        signIn("twin", "Twin12345").andExpect(redirectedUrl("/login?chooseSchool"));
        arrivesIn(signIn("twin", "Twin12345", new Cookie("SCHOOL", "LAKE")), "LAKE");
        mvc.perform(get("/login").param("school", " hill  view school ")).andExpect(model().attribute("schoolCode", "HILL"));
        arrivesIn(mvc.perform(post("/login").with(csrf()).param("school", "HILL").param("username", "twin").param("password", "Twin12345")), "HILL");
    }

    @Test
    void aPausedSchoolSaysSoOnlyToItsOwnPeople() throws Exception {
        sql("update schools set active = false where code = 'LAKE'");
        signIn("meera", "Meera12345").andExpect(redirectedUrl("/login?paused"));
        signIn("meera", "Wrong12345").andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void guessingIsLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            signIn("meera", "Wrong12345").andExpect(redirectedUrl("/login?error"));
        }
        signIn("meera", "Meera12345").andExpect(redirectedUrl("/login?error"));   // the account is locked as usual

        for (int i = 0; i < 10; i++) {
            signIn("admin", "Wrong12345").andExpect(redirectedUrl("/login?error"));
        }
        signIn("admin", "Hill12345").andExpect(redirectedUrl("/login?error"));
        // Guessing without a school locks nobody out of the school's own page.
        arrivesIn(mvc.perform(post("/login").with(csrf()).param("school", "HILL").param("username", "admin").param("password", "Hill12345")), "HILL");
    }

    @Test
    void passwordResetFindsTheAccount() throws Exception {
        mvc.perform(get("/forgot-password")).andExpect(status().isOk());
        mvc.perform(post("/forgot-password").with(csrf()).param("usernameOrEmail", "meera@lake.test")).andExpect(model().attribute("sent", true));
        assertThat(jdbc.queryForObject("select count(*) from password_reset_tokens t join users u on u.id = t.user_id where u.username = 'meera'", Integer.class))
                .isEqualTo(1);
        mvc.perform(post("/forgot-password").with(csrf()).param("usernameOrEmail", "nobody@lake.test")).andExpect(model().attribute("sent", true));
    }

    @Test
    void registeringAsksForTheNameAndGoesOn() throws Exception {
        mvc.perform(get("/register/request")).andExpect(redirectedUrl("/login?chooseSchool=/register/request"));
        mvc.perform(get("/login?chooseSchool=/register/request")).andExpect(model().attribute("nextPage", "/register/request"));
        mvc.perform(get("/login?chooseSchool=//evil.test")).andExpect(model().attribute("nextPage", "/login"));
        mvc.perform(get("/register/request").param("school", "Lake Side College")).andExpect(status().isOk());
        mvc.perform(get("/register/request").param("school", "Typo School")).andExpect(redirectedUrl("/login?chooseSchool=/register/request&unknown"));
    }

    @Test
    void aNewSchoolGetsItsCodeFromTheName() throws Exception {
        var administrator = (MockHttpSession) signIn("superadmin", administratorPassword).andReturn().getRequest().getSession();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/admin/schools").session(administrator).with(csrf()).param("type", "SCHOOL").param("name", "Green Valley Public School")
                    .param("code", "").param("state", "Kerala").param("adminName", "Boss").param("adminUsername", "boss" + i)
                    .param("adminPassword", "First12345").param("confirmPassword", "First12345")).andExpect(redirectedUrl("/admin/schools"));
        }
        schools.invalidate();
        assertThat(schools.byCode("GVPS")).isPresent();
        assertThat(schools.byCode("GVPS2")).isPresent();
        assertThat(schools.byCodeOrName("Green Valley Public School")).isEmpty();   // two have this name
        signIn("boss1", "First12345").andExpect(redirectedUrl("/profile/password?first"));
    }
}
