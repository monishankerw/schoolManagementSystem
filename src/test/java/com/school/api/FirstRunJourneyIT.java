package com.school.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.Student;
import com.school.repository.AuditLogRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Reproduces a fresh installation without APP_ADMIN_PASSWORD (no user accounts at all) and walks the whole path:
 * first-run setup -> admin admits a student -> parent registers via the API -> parent logs in via the API.
 */
@SpringBootTest(properties = "app.registration.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class FirstRunJourneyIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.school.security.RateLimiter rateLimiter;
    @Autowired StudentRepository studentRepository;
    @Autowired SectionRepository sectionRepository;
    @Autowired AuditLogRepository auditLogRepository;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void emptyUsersTable() {
        rateLimiter.reset();
        jdbc.update("delete from users");   // FKs cascade / set null, exactly like a fresh database
    }

    private ResultActions postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private Map<String, Object> setupBody() {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("email", "head@school.test");
        b.put("fullName", "School Admin");
        b.put("username", "principaladmin");
        b.put("password", "Admin2026x");
        b.put("confirmPassword", "Admin2026x");
        return b;
    }

    @Test
    void loginPageOffersSetupWhenNoUsersExist() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(model().attribute("setupRequired", true));
        mvc.perform(get("/setup")).andExpect(status().isOk()).andExpect(view().name("setup"));
    }

    private static String lastCode(CapturedOutput log) {
        Matcher m = Pattern.compile("new account \\(first owner\\) is shown here:\\s+(\\d{6})").matcher(log.getAll());
        String code = null;
        while (m.find()) {
            code = m.group(1);
        }
        return code;
    }

    private String begin() throws Exception {
        return json.readTree(postJson("/api/auth/setup", setupBody()).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString()).get("setupId").asText();
    }

    @Test
    void wrongCodeIsRefusedAndOtherComputersToo(CapturedOutput log) throws Exception {
        String id = begin();
        String code = lastCode(log);
        postJson("/api/auth/setup/verify", Map.of("setupId", id, "code", code.equals("000000") ? "111111" : "000000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Incorrect code")));
        // The owner's code must not open the administrator account.
        postJson("/api/auth/setup/admin/verify", Map.of("setupId", id, "code", code)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/setup").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(setupBody()))
                .with(r -> { r.setRemoteAddr("203.0.113.9"); return r; })).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from users", Long.class)).isZero();
    }

    @Test
    void administratorIsCreatedOnThePages(CapturedOutput log) throws Exception {
        var begun = mvc.perform(post("/setup").with(csrf()).param("fullName", "Head").param("username", "head")
                        .param("email", "head@school.test").param("password", "Admin2026x").param("confirmPassword", "Admin2026x"))
                .andExpect(redirectedUrl("/setup/verify")).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) begun.getRequest().getSession();
        mvc.perform(get("/setup/verify").session(session)).andExpect(status().isOk()).andExpect(view().name("setup-verify"));
        mvc.perform(get("/setup/admin/verify").session(session)).andExpect(redirectedUrl("/setup/admin"));
        mvc.perform(post("/setup/verify").with(csrf()).session(session).param("code", lastCode(log)))
                .andExpect(redirectedUrl("/school/SSPS/login?setup"));
        assertThat(jdbc.queryForObject("select count(*) from users u join schools s on s.id = u.school_id "
                + "where u.username = 'head' and s.platform = false", Long.class)).isEqualTo(1);
    }

    @Test
    void fullJourneyFromEmptyDatabaseToParentLogin(CapturedOutput log) throws Exception {
        // 1. First owner via the code
        String id = begin();
        postJson("/api/auth/setup/verify", Map.of("setupId", id, "code", lastCode(log)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_OWNER"));
        postJson("/api/auth/setup", setupBody()).andExpect(status().isBadRequest());   // setup is closed now
        mvc.perform(get("/setup")).andExpect(redirectedUrl("/login"));

        String adminToken = json.readTree(postJson("/api/auth/login",
                Map.of("username", "principaladmin", "password", "Admin2026x"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.username").value("principaladmin"));

        // 2. Admin admits a student (web form)
        Long section = sectionRepository.findAllWithDetails().get(0).getId();
        mvc.perform(post("/students").with(csrf()).with(user("principaladmin").roles("OWNER"))
                        .param("firstName", "Diya").param("lastName", "Menon").param("dateOfBirth", "2015-03-08")
                        .param("gender", "FEMALE").param("admissionDate", "2026-06-01").param("sectionId", section.toString())
                        .param("status", "ACTIVE").param("motherName", "Lakshmi Menon").param("parentPhone", "9447001122"))
                .andExpect(status().is3xxRedirection());
        Student diya = studentRepository.search("Diya", null, null, null, PageRequest.of(0, 1)).getContent().get(0);

        // 3. Parent registers through the API with the admission number and the mobile given at admission
        Map<String, Object> reg = new LinkedHashMap<>();
        reg.put("accountType", "PARENT");
        reg.put("admissionNo", diya.getAdmissionNo());
        reg.put("parentPhone", "9447001122");
        reg.put("username", "lakshmi");
        reg.put("password", "Family2026");
        reg.put("confirmPassword", "Family2026");
        postJson("/api/auth/register", reg).andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_PARENT"));

        // 4. Parent logs in through the API and is recognised
        JsonNode tokens = json.readTree(postJson("/api/auth/login", Map.of("username", "lakshmi", "password", "Family2026"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Lakshmi Menon"));
    }

    @Test
    void rejectedRegistrationRecordsTheRealReasonForTheOffice() throws Exception {
        Map<String, Object> reg = new LinkedHashMap<>();
        reg.put("accountType", "PARENT");
        reg.put("admissionNo", "ADM-DOES-NOT-EXIST");
        reg.put("parentPhone", "9447001122");
        reg.put("username", "someone");
        reg.put("password", "Family2026");
        reg.put("confirmPassword", "Family2026");
        postJson("/api/auth/register", reg).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("do not match our records")));
        assertThat(auditLogRepository.search("REGISTER_REJECTED", PageRequest.of(0, 50)).getContent())
                .anyMatch(a -> a.getDetails().contains("ADM-DOES-NOT-EXIST") && a.getDetails().contains("admission number not found"));
    }
}
