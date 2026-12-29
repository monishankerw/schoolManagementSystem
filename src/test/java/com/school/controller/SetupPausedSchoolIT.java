package com.school.controller;

import com.school.tenancy.SchoolDirectory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The first owner must be able to sign in, so the account never goes to a paused school. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:setup_paused;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class SetupPausedSchoolIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired SchoolDirectory schools;

    private void sql(String sql) {
        tx.executeWithoutResult(s -> jdbc.update(sql));
        schools.invalidate();
    }

    @Test
    void theFirstOwnerGoesToASchoolThatIsOpen(CapturedOutput output) throws Exception {
        sql("delete from users");
        sql("update schools set active = false where platform = false");
        mvc.perform(get("/setup")).andExpect(redirectedUrl("/login"));   // nothing to set up while all are paused

        sql("insert into schools (name, code, institution_type, active, platform, created_at, version) "
                + "values ('Open School', 'OPEN1', 'SCHOOL', true, false, current_timestamp, 0)");
        mvc.perform(get("/setup")).andExpect(status().isOk());
        var session = (MockHttpSession) mvc.perform(post("/setup").with(csrf()).param("fullName", "Boss").param("username", "boss")
                        .param("email", "boss@school.test").param("password", "Boss12345").param("confirmPassword", "Boss12345"))
                .andExpect(redirectedUrl("/setup/verify")).andReturn().getRequest().getSession();
        Matcher code = Pattern.compile("is shown here:\\s+(\\d{6})").matcher(output.getAll());
        assertThat(code.find()).isTrue();
        mvc.perform(post("/setup/verify").with(csrf()).session(session).param("code", code.group(1)))
                .andExpect(redirectedUrl("/school/OPEN1/login?setup"));
        assertThat(jdbc.queryForObject("select s.code from users u join schools s on s.id = u.school_id where u.username = 'boss'", String.class))
                .isEqualTo("OPEN1");
        mvc.perform(post("/login").with(csrf()).param("school", "OPEN1").param("username", "boss").param("password", "Boss12345"))
                .andExpect(redirectedUrl("/dashboard"));
    }
}
