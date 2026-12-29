package com.school.subscription;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.enums.SubscriptionPlan;
import com.school.repository.SchoolRepository;
import com.school.repository.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Free trial of 10 logins with enforcement on, then license-key activation. */
@SpringBootTest(properties = {"app.subscription.enforce=true", "app.subscription.vendor-token=vendor-secret-token"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubscriptionIT {

    static final KeyPair VENDOR;

    static {
        try {
            VENDOR = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void keys(DynamicPropertyRegistry r) {
        r.add("app.subscription.license-public-key", () -> Base64.getEncoder().encodeToString(VENDOR.getPublic().getEncoded()));
        r.add("app.subscription.license-private-key", () -> Base64.getEncoder().encodeToString(VENDOR.getPrivate().getEncoded()));
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired SubscriptionRepository subscriptionRepository;
    @Autowired SchoolRepository schoolRepository;
    @Autowired LicenseKeyService licenseKeys;
    @Autowired TransactionTemplate tx;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void freshTrial() {
        commit("delete from subscription_licenses");
        commit("update subscriptions set plan = 'TRIAL', trial_login_limit = 10, logins_used = 0, expires_at = null, activated_at = null");
    }

    private int loginsUsed() {
        return jdbc.queryForObject("select logins_used from subscriptions", Integer.class);
    }

    private String schoolCode() {
        return schoolRepository.findFirstByOrderByIdAsc().orElseThrow().getCode();
    }

    private MockHttpSession adminRestrictedSession() throws Exception {
        commit("update subscriptions set logins_used = 10");
        return (MockHttpSession) mvc.perform(formLogin("/login").user("admin").password("Admin@12345"))
                .andExpect(redirectedUrl("/subscription"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void tenLoginsAreAllowedThenNewLoginsAreRefused() throws Exception {
        for (int i = 1; i <= 10; i++) {
            mvc.perform(formLogin("/login").user("teacher").password("Demo@12345"))
                    .andExpect(authenticated()).andExpect(redirectedUrl("/dashboard"));
            assertThat(loginsUsed()).isEqualTo(i);
        }
        mvc.perform(formLogin("/login").user("teacher").password("Demo@12345"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?trialEnded"));
        mvc.perform(formLogin("/login").user("parent").password("Demo@12345"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?trialEnded"));
        assertThat(loginsUsed()).isEqualTo(10);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"teacher\",\"password\":\"Demo@12345\"}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("free trial has ended")));

        // The sign-in page's API: same rules, and nobody stays signed in after a refusal.
        mvc.perform(post("/api/auth/session").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"teacher\",\"password\":\"Demo@12345\"}"))
                .andExpect(status().isForbidden()).andExpect(unauthenticated())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("free trial has ended")));
        mvc.perform(post("/api/auth/session").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@12345\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.redirect").value("/subscription"));
    }

    @Test
    void wrongPasswordsDoNotUseTrialLogins() throws Exception {
        mvc.perform(formLogin("/login").user("teacher").password("wrong")).andExpect(unauthenticated());
        assertThat(loginsUsed()).isZero();
    }

    @Test
    void apiLoginsCountToo() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"teacher\",\"password\":\"Demo@12345\"}")).andExpect(status().isOk());
        assertThat(loginsUsed()).isEqualTo(1);
    }

    @Test
    void administratorAfterTrialOnlyReachesTheSubscriptionPage() throws Exception {
        MockHttpSession session = adminRestrictedSession();
        mvc.perform(get("/students").session(session)).andExpect(redirectedUrl("/subscription"));
        mvc.perform(get("/dashboard").session(session)).andExpect(redirectedUrl("/subscription"));
        mvc.perform(get("/api/academics/classes").session(session)).andExpect(status().isPaymentRequired());
        mvc.perform(get("/subscription").session(session)).andExpect(status().isOk());
    }

    @Test
    void simultaneousLoginsCannotExceedTheLimit() throws Exception {
        Long schoolId = schoolRepository.findFirstByOrderByIdAsc().orElseThrow().getId();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            results.add(pool.submit(() -> tx.execute(s -> subscriptionRepository.consumeTrialLogin(schoolId))));
        }
        int granted = 0;
        for (Future<Integer> f : results) {
            granted += f.get();
        }
        pool.shutdown();
        assertThat(granted).isEqualTo(10);
        assertThat(loginsUsed()).isEqualTo(10);
    }

    @Test
    void vendorIssuesKeyAndAdministratorActivatesIt() throws Exception {
        mvc.perform(post("/api/vendor/licenses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"schoolCode\":\"" + schoolCode() + "\",\"plan\":\"YEARLY\"}"))
                .andExpect(status().isNotFound());   // no token: endpoint invisible
        String key = json.readTree(mvc.perform(post("/api/vendor/licenses").header("X-Vendor-Token", "vendor-secret-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"schoolCode\":\"" + schoolCode() + "\",\"plan\":\"YEARLY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("licenseKey").asText();

        MockHttpSession session = adminRestrictedSession();
        mvc.perform(post("/subscription/activate").session(session).with(csrf()).param("licenseKey", key))
                .andExpect(redirectedUrl("/subscription"))
                .andExpect(flash().attribute("successMessage", org.hamcrest.Matchers.containsString("YEARLY subscription active until")));
        mvc.perform(get("/students").session(session)).andExpect(status().isOk());   // restriction lifted at once

        // Paid plan: unlimited logins, trial counter untouched
        for (int i = 0; i < 3; i++) {
            mvc.perform(formLogin("/login").user("teacher").password("Demo@12345")).andExpect(authenticated());
        }
        assertThat(jdbc.queryForObject("select plan from subscriptions", String.class)).isEqualTo("YEARLY");

        mvc.perform(post("/subscription/activate").session(session).with(csrf()).param("licenseKey", key))
                .andExpect(flash().attribute("errorMessage", org.hamcrest.Matchers.containsString("already been used")));
    }

    @Test
    void wrongSchoolExpiredAndForgedKeysAreRefused() throws Exception {
        MockHttpSession session = adminRestrictedSession();
        String otherSchool = licenseKeys.issue("OTHER", SubscriptionPlan.YEARLY, LocalDate.now().plusYears(1));
        mvc.perform(post("/subscription/activate").session(session).with(csrf()).param("licenseKey", otherSchool))
                .andExpect(flash().attribute("errorMessage", org.hamcrest.Matchers.containsString("another school")));
        String expired = licenseKeys.issue(schoolCode(), SubscriptionPlan.MONTHLY, LocalDate.now().minusDays(1));
        mvc.perform(post("/subscription/activate").session(session).with(csrf()).param("licenseKey", expired))
                .andExpect(flash().attribute("errorMessage", org.hamcrest.Matchers.containsString("expired")));
        KeyPair attacker = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        com.school.config.AppProperties p = new com.school.config.AppProperties();
        p.getSubscription().setLicensePrivateKey(Base64.getEncoder().encodeToString(attacker.getPrivate().getEncoded()));
        String forged = new LicenseKeyService(p).issue(schoolCode(), SubscriptionPlan.YEARLY, LocalDate.now().plusYears(10));
        mvc.perform(post("/subscription/activate").session(session).with(csrf()).param("licenseKey", forged))
                .andExpect(flash().attribute("errorMessage", org.hamcrest.Matchers.containsString("not genuine")));
        mvc.perform(get("/students").session(session)).andExpect(redirectedUrl("/subscription"));   // still restricted
    }

    @Test
    void expiredPaidPlanBlocksNewLogins() throws Exception {
        commit("update subscriptions set plan = 'MONTHLY', expires_at = ?", java.time.LocalDateTime.now().minusDays(1));
        mvc.perform(formLogin("/login").user("teacher").password("Demo@12345"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?trialEnded"));
    }

    @Test
    void statusApiForAdministrators() throws Exception {
        String token = json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"Admin@12345\"}")).andReturn().getResponse()
                .getContentAsString()).get("accessToken").asText();
        mvc.perform(get("/api/subscription").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trial").value(true))
                .andExpect(jsonPath("$.loginsUsed").value(1))
                .andExpect(jsonPath("$.trialRemaining").value(9));
    }

    /** Auto-commit is off (see application.properties), so a direct write needs a transaction to be kept. */
    private void commit(String sql, Object... args) {
        tx.executeWithoutResult(status -> jdbc.update(sql, args));
    }
}
