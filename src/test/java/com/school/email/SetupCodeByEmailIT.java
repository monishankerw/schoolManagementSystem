package com.school.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;
import com.school.entity.enums.MailProvider;
import com.school.security.RateLimiter;
import com.school.tenancy.SchoolDirectory;
import com.school.tenancy.SchoolScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** First-run codes by email. From outside they only ever go to the address set on the server. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:setup_mail;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1", "app.super-admin.password=", "app.super-admin.email=boss@school.test",
        "app.bootstrap.admin-email=boss@school.test",
        "app.mail.custom.host=127.0.0.1", "app.mail.custom.port=3926", "app.mail.custom.start-tls=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SetupCodeByEmailIT {

    @RegisterExtension
    static GreenMailExtension mail = new GreenMailExtension(new ServerSetup(3926, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @Autowired MockMvc mvc;
    @Autowired SchoolDirectory schools;
    @Autowired EmailSettingsService settings;
    @Autowired EmailWorker worker;
    @Autowired RateLimiter rateLimiter;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void start() {
        rateLimiter.reset();
        removeOwner();
        provider(MailProvider.CUSTOM_SMTP);
    }

    /** In a transaction: the connection pool does not commit by itself. */
    private void removeOwner() {
        tx.executeWithoutResult(s -> jdbc.update("delete from users where school_id = ?", schools.platform().id()));
    }

    private void provider(MailProvider p) {
        SchoolScope.run(schools.platform().id(), () -> settings.update(p, "office@school.test", "SmartSchool", null, true, true));
    }

    private String lastMail(String pattern) {
        worker.processDue();
        var messages = mail.getReceivedMessages();
        var last = messages[messages.length - 1];
        try {
            assertThat(last.getAllRecipients()).hasSize(1);
            assertThat(last.getAllRecipients()[0].toString()).containsIgnoringCase("boss@school.test");
        } catch (jakarta.mail.MessagingException e) {
            throw new IllegalStateException(e);
        }
        Matcher m = Pattern.compile(pattern).matcher(body(last));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private static final String OTP = "letter-spacing:6px[^>]*>(\\d{6})<";

    /** A visitor from the internet, as nginx passes the request on. */
    private ResultActions details(String email) throws Exception {
        return mvc.perform(post("/setup/admin").with(csrf()).with(r -> { r.setRemoteAddr("203.0.113.9"); return r; })
                .header("X-Real-IP", "203.0.113.9").param("fullName", "Boss").param("username", "superadmin").param("email", email)
                .param("password", "Owner12345").param("confirmPassword", "Owner12345"));
    }

    @Test
    void ownerVerifiesTheEmailedCode() throws Exception {
        details("thief@evil.test").andExpect(status().isOk()).andExpect(model().attributeExists("setupError"));
        worker.processDue();
        assertThat(mail.getReceivedMessages()).isEmpty();

        var session = (MockHttpSession) details("Boss@School.test").andExpect(redirectedUrl("/setup/admin/verify"))
                .andReturn().getRequest().getSession();
        assertThat(schools.superAdminExists()).isFalse();
        String code = lastMail(OTP);
        mvc.perform(post("/setup/admin/verify").with(csrf()).session(session).param("code", code))
                .andExpect(redirectedUrl("/login?school=PLATFORM&setup"));
        assertThat(jdbc.queryForObject("select email_verified from users where username = 'superadmin' and school_id = ?",
                Boolean.class, schools.platform().id())).isTrue();
        mvc.perform(post("/login").with(csrf()).param("school", "PLATFORM").param("username", "superadmin").param("password", "Owner12345"))
                .andExpect(redirectedUrl("/admin/schools"));
    }

    @Test
    void sameThroughTheApi() throws Exception {
        String body = "{\"fullName\":\"Boss\",\"username\":\"superadmin\",\"email\":\"boss@school.test\",\"password\":\"Owner12345\","
                + "\"confirmPassword\":\"Owner12345\"}";
        String answer = mvc.perform(post("/api/auth/setup/admin").contentType("application/json").content(body))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String id = new ObjectMapper().readTree(answer).get("setupId").asText();
        String code = lastMail(OTP);
        assertThat(answer).doesNotContain(code);
        mvc.perform(post("/api/auth/setup/admin/verify").contentType("application/json")
                .content("{\"setupId\":\"unknown\",\"code\":\"" + code + "\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/setup/admin/verify").contentType("application/json")
                .content("{\"setupId\":\"" + id + "\",\"code\":\"" + code + "\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/auth/setup/admin").contentType("application/json").content(body)).andExpect(status().isBadRequest());
    }

    @Test
    void sendingCodesIsLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            details("boss@school.test").andExpect(redirectedUrl("/setup/admin/verify"));
        }
        details("boss@school.test").andExpect(status().isOk()).andExpect(model().attributeExists("setupError"));
    }

    /** Last: it removes every account of the first school. */
    @Test
    void firstAdministratorGetsTheCodeOnlyAtTheConfiguredAddress() throws Exception {
        tx.executeWithoutResult(s -> jdbc.update("delete from users"));
        SchoolScope.run(schools.firstSchool().orElseThrow().id(),
                () -> settings.update(MailProvider.CUSTOM_SMTP, "office@school.test", "SmartSchool", null, true, true));
        for (String to : new String[]{"thief@evil.test", "boss@school.test"}) {
            var result = mvc.perform(post("/setup").with(csrf()).header("X-Real-IP", "203.0.113.9").param("fullName", "Admin")
                    .param("username", "firstadmin").param("email", to).param("password", "Admin12345")
                    .param("confirmPassword", "Admin12345"));
            if (to.startsWith("thief")) {
                result.andExpect(model().attributeExists("setupError"));
                worker.processDue();
                assertThat(mail.getReceivedMessages()).isEmpty();
                continue;
            }
            var session = (MockHttpSession) result.andExpect(redirectedUrl("/setup/verify")).andReturn().getRequest().getSession();
            mvc.perform(post("/setup/verify").with(csrf()).session(session).param("code", lastMail(OTP)))
                    .andExpect(redirectedUrl("/school/SSPS/login?setup"));
        }
        assertThat(jdbc.queryForObject("select email_verified from users where username = 'firstadmin'", Boolean.class)).isTrue();
    }

    private static String body(jakarta.mail.internet.MimeMessage message) {
        return GreenMailUtil.getBody(message).replace("=\r\n", "").replace("=3D", "=");
    }
}
