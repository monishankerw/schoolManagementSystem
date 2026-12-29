package com.school.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.enums.Permission;
import com.school.entity.enums.RoleName;
import com.school.service.OtpService;
import com.school.service.PermissionService;
import com.school.tenancy.SchoolDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Locking, email codes, permissions, owners managed by the administrator, colours and photos. Uses a database of its own. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:accounts;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountsAndBrandingIT {

    private static final String DEMO = "Demo@12345";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired RateLimiter rateLimiter;
    @Autowired SchoolDirectory schools;
    @Autowired PermissionService permissions;
    @MockitoSpyBean OtpService otp;

    @BeforeEach
    void start() {
        rateLimiter.reset();
        doReturn(true).when(otp).canSendEmail();   // the emails themselves stay in the outbox
    }

    private void sql(String sql, Object... args) {
        tx.executeWithoutResult(s -> jdbc.update(sql, args));
    }

    private MvcResult tryLogin(String school, String username, String password) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("school", school).param("username", username).param("password", password)).andReturn();
    }

    private MockHttpSession login(String school, String username, String password) throws Exception {
        MvcResult r = tryLogin(school, username, password);
        assertThat(r.getResponse().getRedirectedUrl()).doesNotContain("/login").doesNotContain("first");
        return (MockHttpSession) r.getRequest().getSession();
    }

    private MockHttpSession superAdmin() throws Exception {
        return login("PLATFORM", "superadmin", "Owner@12345");
    }

    private MockHttpSession owner() throws Exception {
        return login("SSPS", "admin", "Admin@12345");
    }

    /** A second school with an owner who has chosen a password. */
    private Long otherSchool() throws Exception {
        if (schools.byCode("OTHER-1").isEmpty()) {
            mvc.perform(post("/admin/schools").session(superAdmin()).with(csrf()).param("name", "Other School").param("code", "OTHER-1")
                    .param("state", "Bihar").param("adminName", "Olga").param("adminUsername", "olga").param("adminPassword", "First12345"))
                    .andExpect(redirectedUrl("/admin/schools"));
            sql("update users set must_change_password = false where username = 'olga'");
        }
        return schools.byCode("OTHER-1").orElseThrow().id();
    }

    // ---------- sign-in addresses ----------

    @Test
    void everySchoolHasItsOwnSignInAddress() throws Exception {
        otherSchool();
        mvc.perform(get("/school/OTHER-1/login")).andExpect(status().isOk()).andExpect(model().attribute("askSchool", false))
                .andExpect(model().attribute("schoolName", "Other School"));
        mvc.perform(get("/admin/login")).andExpect(status().isOk()).andExpect(model().attribute("askSchool", false))
                .andExpect(model().attribute("platformChosen", true));
        mvc.perform(get("/school/NOPE/login")).andExpect(redirectedUrl("/login?chooseSchool"));
    }

    // ---------- locking ----------

    @Test
    void fiveWrongPasswordsLockTheAccountForAWhile() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(tryLogin("SSPS", "accountant", "wrong").getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        }
        assertThat(tryLogin("SSPS", "accountant", DEMO).getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'ACCOUNT_LOCKED'", Long.class)).isEqualTo(1);
        sql("update users set locked_until = ? where username = 'accountant'", LocalDateTime.now().minusSeconds(1));
        login("SSPS", "accountant", DEMO);
        assertThat(jdbc.queryForObject("select failed_logins from users where username = 'accountant'", Integer.class)).isZero();
    }

    // ---------- email codes ----------

    private MockHttpSession askForCode(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login/otp").with(csrf()).param("school", "SSPS").param("email", email)
                .cookie(new jakarta.servlet.http.Cookie("SCHOOL", "SSPS"))).andExpect(redirectedUrl("/login/otp/code"))
                .andReturn().getRequest().getSession();
    }

    /** The real code exists only as a hash and in the email, so the newest one is replaced by a known one. */
    private void codeIs(String code) {
        try {
            String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(("00:" + code).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            sql("update otp_codes set salt = '00', code_hash = ? where id = (select * from (select max(id) from otp_codes) x)", hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String enter(MockHttpSession session, String code) throws Exception {
        return mvc.perform(post("/login/otp/verify").session(session).with(csrf()).param("code", code)
                .cookie(new jakarta.servlet.http.Cookie("SCHOOL", "SSPS"))).andReturn().getResponse().getRedirectedUrl();
    }

    @Test
    void codeFromTheEmailSignsInOnce() throws Exception {
        sql("update users set email = 'principal@school.test' where username = 'principal'");
        MockHttpSession session = askForCode("Principal@School.test");
        codeIs("123456");
        assertThat(enter(session, "654321")).isEqualTo("/login/otp/code?error");
        assertThat(enter(session, "123456")).isEqualTo("/dashboard");
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());

        rateLimiter.reset();
        MockHttpSession again = new MockHttpSession();
        again.setAttribute(OtpLogin.EMAIL, "principal@school.test");
        assertThat(enter(again, "123456")).isEqualTo("/login/otp/code?error");   // used
    }

    @Test
    void codeStopsWorkingAfterFiveWrongOnesAndAfterFiveMinutes() throws Exception {
        sql("update users set email = 'librarian@school.test' where username = 'librarian'");
        MockHttpSession session = askForCode("librarian@school.test");
        codeIs("123456");
        for (int i = 0; i < 5; i++) {
            assertThat(enter(session, "000000")).startsWith("/login/otp/code?");
        }
        rateLimiter.reset();
        assertThat(enter(session, "123456")).isEqualTo("/login/otp/code?error");

        rateLimiter.reset();
        session = askForCode("librarian@school.test");
        codeIs("222222");
        sql("update otp_codes set expires_at = ?", LocalDateTime.now().minusSeconds(1));
        assertThat(enter(session, "222222")).isEqualTo("/login/otp/code?error");
    }

    @Test
    void unknownAddressLooksLikeAKnownOneAndASecondCodeMustWait() throws Exception {
        long before = jdbc.queryForObject("select count(*) from otp_codes", Long.class);
        askForCode("nobody@school.test");
        assertThat(jdbc.queryForObject("select count(*) from otp_codes", Long.class)).isEqualTo(before);
        var second = mvc.perform(post("/login/otp").with(csrf()).cookie(new jakarta.servlet.http.Cookie("SCHOOL", "SSPS"))
                .param("email", "nobody@school.test")).andReturn();
        assertThat(second.getFlashMap().get("error")).isNotNull();
    }

    @Test
    void codeOfOneSchoolDoesNotOpenAnother() throws Exception {
        otherSchool();
        sql("update users set email = 'teacher@school.test' where username = 'teacher'");
        askForCode("teacher@school.test");
        codeIs("123456");
        String body = "{\"email\":\"teacher@school.test\",\"code\":\"123456\"}";
        mvc.perform(post("/api/auth/login/otp/verify").header("X-School-Code", "OTHER-1").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login/otp/verify").header("X-School-Code", "SSPS").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    void wrongCodesAreCountedThroughTheApiToo() throws Exception {
        sql("update users set email = 'parent@school.test' where username = 'parent'");
        askForCode("parent@school.test");
        codeIs("123456");
        for (int i = 0; i < 6; i++) {
            String code = i < 5 ? "00000" + i : "123456";
            mvc.perform(post("/api/auth/login/otp/verify").header("X-School-Code", "SSPS").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"parent@school.test\",\"code\":\"" + code + "\"}")).andExpect(status().isUnauthorized());
        }
        assertThat(jdbc.queryForObject("select max(attempts) from otp_codes o join users u on u.id = o.user_id where u.username = 'parent'",
                Integer.class)).isEqualTo(5);
    }

    // ---------- permissions ----------

    @Test
    void savedPermissionsAreTheOnesInTheCode() {
        Set<String> expected = new TreeSet<>();
        for (RoleName role : PermissionService.adjustableRoles()) {
            for (Permission p : Permission.values()) {
                if (p.isAvailableTo(role)) {
                    expected.add(role + ":" + p);
                }
            }
        }
        Set<String> saved = new TreeSet<>(jdbc.query("select r.name, p.code from role_permissions x join roles r on r.id = x.role_id "
                + "join permissions p on p.id = x.permission_id", (rs, i) -> rs.getString(1).substring(5) + ":" + rs.getString(2)));
        saved.removeIf(s -> s.startsWith("OWNER:"));
        assertThat(saved).isEqualTo(expected);
    }

    @Test
    void switchedOffAreaIsClosedAtOnce() throws Exception {
        MockHttpSession teacher = login("SSPS", "teacher", DEMO);
        mvc.perform(get("/exams").session(teacher)).andExpect(status().isOk());
        MockHttpSession admin = superAdmin();
        String[] all = java.util.Arrays.stream(RoleName.values()).filter(PermissionService.adjustableRoles()::contains)
                .flatMap(r -> java.util.Arrays.stream(Permission.values()).filter(p -> p.isAvailableTo(r)).map(p -> r + ":" + p)).toArray(String[]::new);
        try {
            mvc.perform(post("/admin/permissions").session(admin).with(csrf()).param("allow",
                    java.util.Arrays.stream(all).filter(k -> !k.equals("TEACHER:EXAMS")).toArray(String[]::new)))
                    .andExpect(redirectedUrl("/admin/permissions"));
            mvc.perform(get("/exams").session(teacher)).andExpect(status().isForbidden());
            mvc.perform(get("/api/exams").session(teacher)).andExpect(status().isForbidden());
            mvc.perform(get("/exams").session(owner())).andExpect(status().isOk());
            mvc.perform(get("/admin/permissions").session(admin)).andExpect(status().isOk());
        } finally {
            mvc.perform(post("/admin/permissions").session(admin).with(csrf()).param("allow", all));
        }
        mvc.perform(get("/exams").session(teacher)).andExpect(status().isOk());
        mvc.perform(get("/admin/permissions").session(owner())).andExpect(status().isForbidden());
    }

    // ---------- administrator ----------

    @Test
    void administratorManagesASchoolAndItsOwnersOnly() throws Exception {
        Long id = otherSchool();
        MockHttpSession admin = superAdmin();
        mvc.perform(get("/admin/schools/" + id).session(admin)).andExpect(status().isOk());
        mvc.perform(post("/admin/schools/" + id).session(admin).with(csrf()).param("name", "Other School").param("city", "Patna")
                .param("phone", "9123400001")).andExpect(redirectedUrl("/admin/schools/" + id));
        assertThat(jdbc.queryForObject("select city from schools where id = ?", String.class, id)).isEqualTo("Patna");

        var added = mvc.perform(post("/admin/schools/" + id + "/owners").session(admin).with(csrf()).param("fullName", "Second")
                .param("username", "second").param("email", "")).andReturn();
        String password = (String) added.getFlashMap().get("newPassword");
        assertThat(tryLogin("OTHER-1", "second", password).getResponse().getRedirectedUrl()).isEqualTo("/profile/password?first");
        Long second = jdbc.queryForObject("select id from users where username = 'second'", Long.class);
        String next = (String) mvc.perform(post("/admin/schools/" + id + "/owners/" + second + "/reset-password").session(admin)
                .with(csrf()).param("username", "second")).andReturn().getFlashMap().get("newPassword");
        assertThat(next).isNotEqualTo(password);
        assertThat(tryLogin("OTHER-1", "second", password).getResponse().getRedirectedUrl()).isEqualTo("/login?error");

        // Not through another school's address, and not for other accounts than owners.
        Long first = schools.firstSchool().orElseThrow().id();
        Long teacher = jdbc.queryForObject("select id from users where username = 'teacher'", Long.class);
        String hash = jdbc.queryForObject("select password from users where id = ?", String.class, teacher);
        for (Long school : new Long[]{id, first}) {
            mvc.perform(post("/admin/schools/" + school + "/owners/" + teacher + "/reset-password").session(admin).with(csrf()).param("username", "x"));
        }
        assertThat(jdbc.queryForObject("select password from users where id = ?", String.class, teacher)).isEqualTo(hash);

        mvc.perform(get("/admin/activity").session(admin).param("school", id.toString())).andExpect(status().isOk());
        for (String page : new String[]{"/admin/activity", "/admin/schools/" + id}) {
            mvc.perform(get(page).session(owner())).andExpect(status().isForbidden());
        }
    }

    @Test
    void blockedSchoolIsClosedAndNeedsAReason() throws Exception {
        Long id = otherSchool();
        MockHttpSession admin = superAdmin();
        MockHttpSession olga = login("OTHER-1", "olga", "First12345");
        mvc.perform(post("/admin/schools/" + id + "/access").session(admin).with(csrf()).param("access", "BLOCKED"));
        mvc.perform(get("/students").session(olga)).andExpect(status().isOk());
        try {
            mvc.perform(post("/admin/schools/" + id + "/access").session(admin).with(csrf()).param("access", "BLOCKED").param("reason", "Fraud"));
            mvc.perform(get("/students").session(olga)).andExpect(status().is3xxRedirection());
            assertThat(tryLogin("OTHER-1", "olga", "First12345").getResponse().getRedirectedUrl()).startsWith("/login?");
        } finally {
            mvc.perform(post("/admin/schools/" + id + "/access").session(admin).with(csrf()).param("access", "ACTIVE"));
        }
        login("OTHER-1", "olga", "First12345");
    }

    // ---------- the owner's accounts ----------

    @Test
    void ownerResetsAndDeletesOnlyOwnAccounts() throws Exception {
        otherSchool();
        MockHttpSession owner = owner();
        mvc.perform(post("/users").session(owner).with(csrf()).param("username", "temp.clerk").param("fullName", "Temp")
                .param("password", "Clerk12345").param("enabled", "true").param("roles", "ROLE_EMPLOYEE")).andExpect(status().is3xxRedirection());
        Long clerk = jdbc.queryForObject("select id from users where username = 'temp.clerk'", Long.class);
        MockHttpSession olga = login("OTHER-1", "olga", "First12345");
        for (String action : new String[]{"reset-password", "delete", "toggle", "activation"}) {
            mvc.perform(post("/users/" + clerk + "/" + action).session(olga).with(csrf())).andExpect(status().is4xxClientError());
        }
        assertThat(tryLogin("SSPS", "temp.clerk", "Clerk12345").getResponse().getRedirectedUrl()).isEqualTo("/profile/password?first");
        String password = (String) mvc.perform(post("/users/" + clerk + "/reset-password").session(owner).with(csrf()))
                .andReturn().getFlashMap().get("resetPassword");
        assertThat(tryLogin("SSPS", "temp.clerk", password).getResponse().getRedirectedUrl()).isEqualTo("/profile/password?first");
        mvc.perform(post("/users/" + clerk + "/delete").session(owner).with(csrf())).andExpect(status().is3xxRedirection());
        assertThat(jdbc.queryForObject("select count(*) from users where id = ?", Long.class, clerk)).isZero();
        Long self = jdbc.queryForObject("select min(id) from users where username = 'admin'", Long.class);
        mvc.perform(post("/users/" + self + "/delete").session(owner).with(csrf()));
        assertThat(jdbc.queryForObject("select count(*) from users where id = ?", Long.class, self)).isEqualTo(1);
    }

    // ---------- colours ----------

    @Test
    void coloursBelongToOneSchoolAndArePreviewedWithoutSaving() throws Exception {
        otherSchool();
        MockHttpSession owner = owner();
        mvc.perform(get("/api/branding/preview").session(owner).param("primaryColor", "#0a7d33")).andExpect(status().isOk())
                .andExpect(jsonPath("$.css", containsString("#0a7d33")));
        mvc.perform(get("/api/branding")).andExpect(jsonPath("$.themeCss", not(containsString("#0a7d33"))));
        mvc.perform(post("/settings/branding/theme").session(owner).with(csrf()).param("primaryColor", "#0a7d33").param("footerText", "Our <b>footer</b>"))
                .andExpect(redirectedUrl("/settings/branding"));
        mvc.perform(get("/api/branding").header("X-School-Code", "SSPS")).andExpect(jsonPath("$.themeCss", containsString("#0a7d33")))
                .andExpect(jsonPath("$.footerText").value("Our <b>footer</b>"));
        mvc.perform(get("/api/branding").header("X-School-Code", "OTHER-1")).andExpect(jsonPath("$.themeCss", not(containsString("#0a7d33"))));
        for (String bad : new String[]{"red;}body{display:none", "#12345", "url(//evil)"}) {
            mvc.perform(post("/settings/branding/theme").session(owner).with(csrf()).param("primaryColor", bad))
                    .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("themeForm", "primaryColor"));
            mvc.perform(get("/api/branding/preview").session(owner).param("primaryColor", bad)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/settings/branding/theme").session(login("SSPS", "principal", DEMO)).with(csrf()).param("primaryColor", "#000000"))
                .andExpect(status().isForbidden());
    }

    // ---------- profile ----------

    private static byte[] png(int side) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void photoIsSeenByTheOwnSchoolOnly() throws Exception {
        otherSchool();
        MockHttpSession student = login("SSPS", "student", DEMO);
        mvc.perform(multipart("/profile/photo").file(new MockMultipartFile("file", "me.png", "image/png", "<svg/>".getBytes()))
                .session(student).with(csrf()));
        assertThat(jdbc.queryForObject("select photo_url from users where username = 'student'", String.class)).isNull();
        mvc.perform(multipart("/profile/photo").file(new MockMultipartFile("file", "me.png", "image/png", png(300)))
                .session(student).with(csrf())).andExpect(redirectedUrl("/profile"));
        String url = jdbc.queryForObject("select photo_url from users where username = 'student'", String.class);
        mvc.perform(get(url).session(student)).andExpect(status().isOk());
        mvc.perform(get(url).session(owner())).andExpect(status().isOk());
        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(url).session(login("SSPS", "parent", DEMO))).andExpect(status().isNotFound());
        mvc.perform(get(url).session(login("OTHER-1", "olga", "First12345"))).andExpect(status().isNotFound());
        mvc.perform(post("/profile/photo/remove").session(student).with(csrf())).andExpect(redirectedUrl("/profile"));
        mvc.perform(get(url).session(student)).andExpect(status().isNotFound());
    }

    @Test
    void newEmailNeedsTheCurrentPassword() throws Exception {
        MockHttpSession employee = login("SSPS", "employee", DEMO);
        String body = new ObjectMapper().writeValueAsString(Map.of("email", "new@school.test", "phone", "9123400055"));
        mvc.perform(put("/api/profile").session(employee).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
        mvc.perform(post("/profile").session(employee).with(csrf()).param("email", "new@school.test").param("phone", "9123400055")
                .param("currentPassword", DEMO)).andExpect(redirectedUrl("/profile"));
        assertThat(jdbc.queryForObject("select email from users where username = 'employee'", String.class)).isEqualTo("new@school.test");
    }

    @Test
    void employeeSeesTheOwnRecordOnly() throws Exception {
        MockHttpSession employee = login("SSPS", "employee", DEMO);
        mvc.perform(get("/dashboard").session(employee)).andExpect(redirectedUrl("/my/record"));
        mvc.perform(get("/my/record").session(employee)).andExpect(status().isOk()).andExpect(model().attributeExists("employee"));
        for (String page : new String[]{"/students", "/employees", "/salary", "/fees", "/users", "/library/books"}) {
            mvc.perform(get(page).session(employee)).andExpect(status().isForbidden());
        }
        Long foreign = jdbc.query("select p.id from salary_payments p join employees e on e.id = p.employee_id left join users u "
                + "on u.id = e.user_id where u.username is null or u.username <> 'employee' limit 1", rs -> rs.next() ? rs.getLong(1) : 999999L);
        mvc.perform(get("/my/record/slip/" + foreign).session(employee)).andExpect(status().isNotFound());
    }
}
