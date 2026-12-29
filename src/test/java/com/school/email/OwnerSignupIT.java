package com.school.email;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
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

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A new owner registers a new school from the sign-in page and confirms the address with an emailed code. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:owner_signup;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "app.mail.custom.host=127.0.0.1", "app.mail.custom.port=3927", "app.mail.custom.start-tls=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerSignupIT {

    @RegisterExtension
    static GreenMailExtension mail = new GreenMailExtension(new ServerSetup(3927, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @Autowired MockMvc mvc;
    @Autowired SchoolDirectory schools;
    @Autowired EmailSettingsService settings;
    @Autowired EmailWorker worker;
    @Autowired RateLimiter rateLimiter;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void start() {
        rateLimiter.reset();
        provider(MailProvider.CUSTOM_SMTP);
    }

    private void provider(MailProvider p) {
        SchoolScope.run(schools.platform().id(), () -> settings.update(p, "office@school.test", "SmartSchool", null, true, true));
    }

    private ResultActions details(String school, String email, Map<String, String> more) throws Exception {
        var request = post("/register/school").with(csrf()).with(r -> { r.setRemoteAddr("203.0.113.9"); return r; })
                .param("type", "COLLEGE").param("name", school).param("state", "Kerala").param("adminName", "New Owner")
                .param("adminUsername", "new.owner").param("adminEmail", email).param("adminPassword", "Owner12345")
                .param("confirmPassword", more.getOrDefault("confirmPassword", "Owner12345"));
        if (more.containsKey("code")) {
            request.param("code", more.get("code"));
        }
        return mvc.perform(request);
    }

    private String mailedCode() throws Exception {
        worker.processDue();
        var messages = mail.getReceivedMessages();
        Matcher m = Pattern.compile("letter-spacing:6px[^>]*>(\\d{6})<")
                .matcher(com.icegreen.greenmail.util.GreenMailUtil.getWholeMessage(messages[messages.length - 1]).replace("=\r\n", "").replace("=3D", "="));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Test
    void theLinkIsAlwaysThere() throws Exception {
        mvc.perform(get("/login")).andExpect(model().attribute("ownersEnabled", true));
        mvc.perform(get("/school/SSPS/login")).andExpect(model().attribute("ownersEnabled", true));
        mvc.perform(get("/register/school")).andExpect(status().isOk());
    }

    @Test
    void theCodeCreatesASeparateSchoolWithItsOwner() throws Exception {
        int before = count("select count(*) from users u join schools s on s.id = u.school_id where s.code = 'SSPS'");
        var session = (MockHttpSession) details("Malabar Arts College", "owner@malabar.test", Map.of("code", "SSPS"))
                .andExpect(redirectedUrl("/register/school/verify")).andReturn().getRequest().getSession();
        mvc.perform(get("/register/school/verify").session(session)).andExpect(status().isOk());
        assertThat(count("select count(*) from schools where name = 'Malabar Arts College'")).isZero();   // not before the code

        String code = mailedCode();
        String wrong = code.equals("111111") ? "222222" : "111111";
        mvc.perform(post("/register/school/verify").with(csrf()).session(session).param("code", wrong))
                .andExpect(redirectedUrl("/register/school/verify")).andExpect(flash().attributeExists("setupError"));
        // Another browser cannot use the code.
        mvc.perform(post("/register/school/verify").with(csrf()).param("code", code)).andExpect(flash().attributeExists("setupError"));
        mvc.perform(post("/register/school/verify").with(csrf()).session(session).param("code", code))
                .andExpect(redirectedUrl("/school/MAC/login?setup"));   // the sent institute code was ignored

        assertThat(count("select count(*) from users u join schools s on s.id = u.school_id where s.code = 'SSPS'")).isEqualTo(before);
        assertThat(count("select count(*) from users u join schools s on s.id = u.school_id join user_roles ur on ur.user_id = u.id "
                + "join roles r on r.id = ur.role_id where s.code = 'MAC' and r.name = 'ROLE_OWNER' and u.email_verified = true "
                + "and u.must_change_password = false")).isEqualTo(1);
        var signedIn = (MockHttpSession) mvc.perform(post("/login").with(csrf()).param("username", "new.owner").param("password", "Owner12345"))
                .andExpect(redirectedUrl("/dashboard")).andReturn().getRequest().getSession();
        mvc.perform(get("/users").session(signedIn)).andExpect(status().isOk());
        mvc.perform(get("/admin/schools").session(signedIn)).andExpect(status().isForbidden());
        // Works once.
        mvc.perform(post("/register/school/verify").with(csrf()).session(session).param("code", code)).andExpect(flash().attributeExists("setupError"));
    }

    @Test
    void guessingEndsAfterFiveTries() throws Exception {
        var session = (MockHttpSession) details("Guess School", "guess@x.test", Map.of()).andReturn().getRequest().getSession();
        String code = mailedCode();
        String wrong = code.equals("111111") ? "222222" : "111111";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/register/school/verify").with(csrf()).session(session).param("code", wrong));
        }
        mvc.perform(post("/register/school/verify").with(csrf()).session(session).param("code", code)).andExpect(flash().attributeExists("setupError"));
        assertThat(count("select count(*) from schools where name = 'Guess School'")).isZero();
    }

    @Test
    void wrongDetailsAreRefused() throws Exception {
        details("X School", "", Map.of()).andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("schoolForm", "adminEmail"));
        details("X School", "a@b.test", Map.of("confirmPassword", "Other12345")).andExpect(status().isOk()).andExpect(model().hasErrors());
        worker.processDue();
        assertThat(mail.getReceivedMessages()).isEmpty();
    }

    @Test
    void withoutEmailNobodyFromOutsideGetsFurther() throws Exception {
        provider(MailProvider.LOG);
        details("Y School", "a@b.test", Map.of()).andExpect(status().isOk()).andExpect(model().attributeExists("setupError"));
        // On the computer itself, for trying it out, the code is in the log.
        mvc.perform(post("/register/school").with(csrf()).param("type", "SCHOOL").param("name", "Local School").param("state", "Kerala")
                .param("adminName", "Me").param("adminUsername", "me.local").param("adminEmail", "me@x.test")
                .param("adminPassword", "Owner12345").param("confirmPassword", "Owner12345")).andExpect(redirectedUrl("/register/school/verify"));
    }
}
