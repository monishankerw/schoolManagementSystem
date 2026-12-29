package com.school.controller;

import com.school.tenancy.SchoolDirectory;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Without APP_SUPER_ADMIN_PASSWORD there is no administrator account: it is created at /setup/admin. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:no_owner;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1", "app.super-admin.password="})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SuperAdminMissingIT {

    @Autowired MockMvc mvc;
    @Autowired SchoolDirectory schools;
    @Autowired JdbcTemplate jdbc;

    @Test
    @Order(1)
    void signInPageExplainsTheMissingOwner() throws Exception {
        mvc.perform(get("/login").param("school", "PLATFORM")).andExpect(model().attribute("superAdminMissing", true));
        mvc.perform(get("/login")).andExpect(model().attribute("superAdminMissing", false));
    }

    private MockHttpServletRequestBuilder details(String email, String password, String again) {
        return post("/setup/admin").with(csrf()).param("fullName", "administrator").param("username", "superadmin")
                .param("email", email).param("password", password).param("confirmPassword", again);
    }

    private MvcResult signIn(String school, String password) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("school", school).param("username", "superadmin")
                .param("password", password)).andReturn();
    }

    private MvcResult code(MockHttpSession session, String code) throws Exception {
        return mvc.perform(post("/setup/admin/verify").with(csrf()).session(session).param("code", code)).andReturn();
    }

    private static String lastCode(CapturedOutput log) {
        Matcher m = Pattern.compile("code for the new account \\(Administrator\\) is shown here:\\s+(\\d{6})").matcher(log.getAll());
        String code = null;
        while (m.find()) {
            code = m.group(1);
        }
        return code;
    }

    @Test
    @Order(2)
    void onlyThisComputerMayUseThePageWhileNoOwnerEmailIsSet() throws Exception {
        mvc.perform(get("/setup/admin")).andExpect(status().isOk()).andExpect(model().attribute("allowed", true));
        List<RequestPostProcessor> outside = List.of(
                r -> { r.setRemoteAddr("203.0.113.9"); return r; },
                r -> { r.setLocalAddr("192.168.1.20"); return r; },      // forged X-Forwarded-For from the network
                r -> { r.setServerName("school.example"); return r; },   // DNS rebinding
                r -> { r.addHeader("X-Real-IP", "10.0.0.5"); return r; });   // through the proxy
        for (RequestPostProcessor visitor : outside) {
            mvc.perform(get("/setup/admin").with(visitor)).andExpect(model().attribute("allowed", false));
            mvc.perform(details("thief@evil.test", "Owner12345", "Owner12345").with(visitor))
                    .andExpect(status().isOk()).andExpect(model().attributeExists("setupError"));
        }
        mvc.perform(get("/setup/admin/verify")).andExpect(redirectedUrl("/setup/admin"));
        assertThat(schools.superAdminExists()).isFalse();
    }

    @Test
    @Order(3)
    void ownerIsCreatedOnlyWithTheRightCode(CapturedOutput log) throws Exception {
        mvc.perform(details("boss@school.test", "Owner12345", "Other12345")).andExpect(model().hasErrors());
        mvc.perform(details("", "Owner12345", "Owner12345")).andExpect(model().hasErrors());
        mvc.perform(details("boss@school.test", "short", "short")).andExpect(model().hasErrors());

        // The browser may still remember a school: the administrator must not end up in it.
        MvcResult begun = mvc.perform(details("boss@school.test", "Owner12345", "Owner12345")
                        .cookie(new Cookie("SCHOOL", schools.firstSchool().orElseThrow().code())))
                .andExpect(redirectedUrl("/setup/admin/verify")).andReturn();
        MockHttpSession session = (MockHttpSession) begun.getRequest().getSession();
        mvc.perform(get("/setup/admin/verify").session(session)).andExpect(status().isOk());
        String first = lastCode(log);
        String wrong = first.equals("000000") ? "111111" : "000000";
        assertThat(code(new MockHttpSession(), first).getFlashMap().get("setupError")).isNotNull();   // another browser
        for (int i = 0; i < 5; i++) {
            assertThat(code(session, wrong).getFlashMap().get("setupError")).isNotNull();
        }
        assertThat(code(session, first).getFlashMap().get("setupError").toString()).contains("Too many wrong attempts");
        assertThat(schools.superAdminExists()).isFalse();

        mvc.perform(post("/setup/admin/resend").with(csrf()).session(session)).andExpect(redirectedUrl("/setup/admin/verify"));
        assertThat(code(session, lastCode(log)).getResponse().getRedirectedUrl()).isEqualTo("/login?school=PLATFORM&setup");
        assertThat(jdbc.queryForObject("select count(*) from users u join schools s on s.id = u.school_id "
                + "where u.username = 'superadmin' and s.platform = true and u.email_verified = false", Long.class)).isEqualTo(1);

        assertThat(signIn("PLATFORM", "Owner12345").getResponse().getRedirectedUrl()).isEqualTo("/admin/schools");
        assertThat(signIn(schools.firstSchool().orElseThrow().code(), "Owner12345").getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");

        mvc.perform(get("/setup/admin")).andExpect(redirectedUrl("/login?school=PLATFORM"));
        mvc.perform(details("boss@school.test", "Owner12345", "Owner12345")).andExpect(redirectedUrl("/login?school=PLATFORM"));
        mvc.perform(get("/login").param("school", "PLATFORM")).andExpect(model().attribute("superAdminMissing", false));
    }
}
