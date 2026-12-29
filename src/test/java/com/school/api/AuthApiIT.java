package com.school.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.security.JwtConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end JWT flows: registration, login, protected calls, refresh rotation and token misuse. */
@SpringBootTest(properties = "app.registration.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthApiIT {

    @Autowired MockMvc mvc;
    @Autowired StudentRepository studentRepository;
    @Autowired UserRepository userRepository;
    @Autowired JwtEncoder jwtEncoder;
    private final ObjectMapper json = new ObjectMapper();

    /** An active demo student whose parent and student logins do not exist yet. */
    private Student unlinkedStudent() {
        return studentRepository.findAll().stream()
                .filter(s -> s.getUser() == null && s.getParent() != null && s.getParent().getUser() == null)
                .findFirst().orElseThrow();
    }

    private ResultActions postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private Map<String, Object> parentRegistration(Student s, String username) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accountType", "PARENT");
        body.put("admissionNo", s.getAdmissionNo().toLowerCase());
        body.put("parentPhone", s.getParent().getPrimaryPhone());
        body.put("username", username);
        body.put("email", username + "@example.com");
        body.put("password", "Family2026");
        body.put("confirmPassword", "Family2026");
        return body;
    }

    private JsonNode login(String username, String password) throws Exception {
        String body = postJson("/api/auth/login", Map.of("username", username, "password", password))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void parentRegistersLogsInAndCallsProtectedEndpoint() throws Exception {
        Student s = unlinkedStudent();
        postJson("/api/auth/register", parentRegistration(s, "newparent"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("newparent"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_PARENT"));
        assertThat(studentRepository.findWithDetailsById(s.getId()).orElseThrow().getParent().getUser().getUsername())
                .isEqualTo("newparent");

        JsonNode tokens = login("newparent", "Family2026");
        assertThat(tokens.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(tokens.get("expiresIn").asLong()).isEqualTo(30 * 60);
        assertThat(tokens.get("roles").get(0).asText()).isEqualTo("ROLE_PARENT");

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("newparent"))
                .andExpect(jsonPath("$.lastLoginAt").exists());
    }

    @Test
    void studentRegistersWithDateOfBirth() throws Exception {
        Student s = unlinkedStudent();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accountType", "STUDENT");
        body.put("admissionNo", s.getAdmissionNo());
        body.put("dateOfBirth", s.getDateOfBirth().toString());
        body.put("username", "newstudent");
        body.put("password", "Study2026x");
        body.put("confirmPassword", "Study2026x");
        postJson("/api/auth/register", body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_STUDENT"));
        login("newstudent", "Study2026x");
    }

    @Test
    void wrongVerificationAndUnknownAdmissionGetTheSameMessage() throws Exception {
        Student s = unlinkedStudent();
        Map<String, Object> wrongPhone = parentRegistration(s, "guess1");
        wrongPhone.put("parentPhone", "9000000000");
        Map<String, Object> unknown = parentRegistration(s, "guess2");
        unknown.put("admissionNo", "NOPE-123");

        String m1 = postJson("/api/auth/register", wrongPhone).andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        String m2 = postJson("/api/auth/register", unknown).andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(m1).get("detail").asText()).isEqualTo(json.readTree(m2).get("detail").asText())
                .contains("do not match our records");
        assertThat(userRepository.existsByUsernameIgnoreCase("guess1")).isFalse();
    }

    @Test
    void secondParentRegistrationIsRejected() throws Exception {
        Student s = unlinkedStudent();
        postJson("/api/auth/register", parentRegistration(s, "firstparent")).andExpect(status().isCreated());
        postJson("/api/auth/register", parentRegistration(s, "secondparent"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("already exists")));
    }

    @Test
    void validationErrorsAreReportedPerField() throws Exception {
        Map<String, Object> body = parentRegistration(unlinkedStudent(), "x");
        body.put("password", "short");
        body.put("confirmPassword", "different");
        postJson("/api/auth/register", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.passwordConfirmed").exists());
    }

    @Test
    void staffUsernameCannotBeTaken() throws Exception {
        postJson("/api/auth/register", parentRegistration(unlinkedStudent(), "admin"))
                .andExpect(status().isConflict());
    }

    @Test
    void badCredentialsGiveGenericUnauthorized() throws Exception {
        postJson("/api/auth/login", Map.of("username", "admin", "password", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
        postJson("/api/auth/login", Map.of("username", "nobody-here", "password", "whatever1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void protectedEndpointRequiresValidToken() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Bearer")));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());

        String token = login("admin", "Admin@12345").get("accessToken").asText();
        String tampered = token.substring(0, token.length() - 4) + (token.endsWith("AAAA") ? "BBBB" : "AAAA");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Instant past = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("smartschool-erp").subject("admin")
                .issuedAt(past.minusSeconds(600)).expiresAt(past)
                .claim(JwtConfig.CLAIM_TOKEN_TYPE, JwtConfig.ACCESS).claim(JwtConfig.CLAIM_ROLES, List.of("ROLE_OWNER")).build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTokensAndTokenTypesCannotBeSwapped() throws Exception {
        JsonNode tokens = login("admin", "Admin@12345");
        String access = tokens.get("accessToken").asText();
        String refresh = tokens.get("refreshToken").asText();

        String body = postJson("/api/auth/refresh", Map.of("refreshToken", refresh))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newAccess = json.readTree(body).get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + newAccess)).andExpect(status().isOk());

        // A refresh token is not accepted as an access token, and vice versa.
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refresh)).andExpect(status().isUnauthorized());
        postJson("/api/auth/refresh", Map.of("refreshToken", access))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired refresh token"));
    }

    @Test
    void disablingAnAccountRevokesItsTokensImmediately() throws Exception {
        JsonNode tokens = login("teacher", "Demo@12345");
        User teacher = userRepository.findByUsernameIgnoreCase("teacher").orElseThrow();
        teacher.setEnabled(false);
        userRepository.flush();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().isUnauthorized());
        postJson("/api/auth/refresh", Map.of("refreshToken", tokens.get("refreshToken").asText()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiIsStatelessAndTokensDoNotOpenTheWebApp() throws Exception {
        JsonNode tokens = login("admin", "Admin@12345");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@12345\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"));
        // The JSP application only accepts its own session login, not bearer tokens.
        mvc.perform(get("/dashboard").header("Authorization", "Bearer " + tokens.get("accessToken").asText()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void malformedJsonGivesBadRequest() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
    }
}
