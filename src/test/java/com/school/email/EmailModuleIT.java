package com.school.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;
import com.school.dto.FeePaymentForm;
import com.school.entity.EmailNotification;
import com.school.entity.FeeReceipt;
import com.school.entity.FeeStructure;
import com.school.entity.Student;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;
import com.school.entity.enums.MailProvider;
import com.school.entity.enums.PaymentMode;
import com.school.repository.EmailNotificationRepository;
import com.school.repository.FeeStructureRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.security.RateLimiter;
import com.school.service.FeeService;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * End-to-end email tests against a real SMTP server (GreenMail): outbox written in the business transaction,
 * delivery by the worker with PDF attachments, deduplication, retries with backoff, failure and manual retry, atomic
 * claiming, password reset, OTP, rate limits, templates, admin API/pages and school isolation.
 * Not @Transactional: the worker uses its own transactions, so test data is committed and cleaned up afterwards.
 */
@SpringBootTest(properties = {
        "app.mail.custom.host=127.0.0.1",
        "app.mail.custom.port=3925",
        "app.mail.custom.start-tls=false",
        "app.mail.backoff-base-seconds=1",
        "app.base-url=https://school.test"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailModuleIT {

    static final ServerSetup SMTP = new ServerSetup(3925, "127.0.0.1", ServerSetup.PROTOCOL_SMTP);

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmailWorker worker;
    @Autowired EmailSettingsService settingsService;
    @Autowired EmailNotificationRepository notificationRepository;
    @Autowired EmailEvents emailEvents;
    @Autowired FeeService feeService;
    @Autowired StudentRepository studentRepository;
    @Autowired FeeStructureRepository structureRepository;
    @Autowired UserRepository userRepository;
    @Autowired RateLimiter rateLimiter;
    @Autowired TransactionTemplate tx;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void configureCustomSmtp() {
        tx.executeWithoutResult(s -> settingsService.update(MailProvider.CUSTOM_SMTP, "office@school.test",
                "SmartSchool Office", null, true, true));
        rateLimiter.reset();
    }

    @AfterEach
    void cleanUp() {
        commit("delete from email_notifications");
        commit("delete from password_reset_tokens");
        commit("delete from otp_codes");
        commit("delete from email_templates");
        commit("delete from fee_receipts where payment_id in (select id from fee_payments where payment_reference like 'mailtest-%')");
        commit("delete from fee_payments where payment_reference like 'mailtest-%'");
    }

    private ResultActions postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private Student studentWithParentEmail(String admissionNo, String email) {
        Student s = studentRepository.findAll().stream().filter(x -> x.getAdmissionNo().equals(admissionNo)).findFirst().orElseThrow();
        commit("update parents set email = ? where id = (select parent_id from students where id = ?)", email, s.getId());
        return s;
    }

    private FeeReceipt collectTuition(Student s, String amount) {
        return tx.execute(st -> {
            Long classId = studentRepository.findWithDetailsById(s.getId()).orElseThrow().getSection().getSchoolClass().getId();
            FeeStructure tuition = structureRepository.search(null, classId).stream()
                    .filter(f -> f.getFeeType().name().equals("TUITION")).findFirst().orElseThrow();
            FeePaymentForm f = new FeePaymentForm();
            f.setStudentId(s.getId());
            f.setFeeStructureId(tuition.getId());
            f.setAmount(new BigDecimal(amount));
            f.setPaymentDate(LocalDate.now());
            f.setPaymentMode(PaymentMode.CASH);
            f.setPaymentReference("mailtest-" + UUID.randomUUID());
            return feeService.collect(f);
        });
    }

    private List<EmailNotification> outbox() {
        return notificationRepository.findAll();
    }

    private static byte[] attachmentBytes(MimeMessage m) throws Exception {
        Multipart mp = (Multipart) m.getContent();
        for (int i = 0; i < mp.getCount(); i++) {
            Part p = mp.getBodyPart(i);
            if (Part.ATTACHMENT.equalsIgnoreCase(p.getDisposition())) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                p.getDataHandler().writeTo(out);
                return out.toByteArray();
            }
        }
        return null;
    }

    @Test
    void feeReceiptIsQueuedInTheSameTransactionAndDeliveredWithPdf() throws Exception {
        Student s = studentWithParentEmail("ADM202600005", "rohit.parent@family.test");
        FeeReceipt receipt = collectTuition(s, "5000");

        List<EmailNotification> queued = outbox();
        assertThat(queued).hasSize(1);
        assertThat(queued.get(0).getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(queued.get(0).getEventId()).isEqualTo("FEE_RECEIPT:" + receipt.getPayment().getId());

        assertThat(worker.processDue()).isEqualTo(1);

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getAllRecipients()[0].toString()).contains("rohit.parent@family.test");
        assertThat(received[0].getSubject()).contains(receipt.getReceiptNo());
        assertThat(received[0].getFrom()[0].toString()).contains("office@school.test");
        assertThat(body(received[0])).contains("5,000.00");
        byte[] pdf = attachmentBytes(received[0]);
        assertThat(pdf).isNotNull();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");

        EmailNotification sent = notificationRepository.findById(queued.get(0).getId()).orElseThrow();
        assertThat(sent.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(sent.getAttempts()).isEqualTo(1);
        assertThat(sent.getSentAt()).isNotNull();
    }

    @Test
    void sameEventIsNeverQueuedTwice() {
        Student s = studentWithParentEmail("ADM202600005", "dedup@family.test");
        FeeReceipt receipt = collectTuition(s, "1000");
        tx.executeWithoutResult(st -> {
            Student detailed = studentRepository.findWithDetailsById(s.getId()).orElseThrow();
            FeeReceipt r = feeService.getReceipt(receipt.getId());
            emailEvents.feePaymentReceived(detailed, r);
            emailEvents.feePaymentReceived(detailed, r);
        });
        assertThat(outbox()).hasSize(1);
    }

    @Test
    void rollbackOfTheBusinessTransactionDiscardsTheEmail() {
        Student s = studentWithParentEmail("ADM202600005", "rollback@family.test");
        try {
            tx.executeWithoutResult(st -> {
                Student detailed = studentRepository.findWithDetailsById(s.getId()).orElseThrow();
                emailEvents.studentAbsent(detailed, LocalDate.now());
                throw new IllegalStateException("business failure");
            });
        } catch (IllegalStateException expected) {
            // the outbox row must disappear with the failed transaction
        }
        assertThat(outbox()).isEmpty();
    }

    @Test
    void failedDeliveryRetriesWithBackoffThenFailsAndCanBeRetriedManually() throws Exception {
        Student s = studentWithParentEmail("ADM202600005", "retry@family.test");
        tx.executeWithoutResult(st -> emailEvents.studentAbsent(studentRepository.findWithDetailsById(s.getId()).orElseThrow(),
                LocalDate.now()));
        Long id = outbox().get(0).getId();

        greenMail.stop();   // SMTP server down
        for (int attempt = 1; attempt <= 4; attempt++) {
            commit("update email_notifications set next_attempt_at = ? where id = ?", java.time.LocalDateTime.now().minusSeconds(1), id);
            worker.processDue();
            EmailNotification n = notificationRepository.findById(id).orElseThrow();
            assertThat(n.getAttempts()).isEqualTo(attempt);
            assertThat(n.getLastError()).isNotBlank();
            if (attempt < 4) {
                assertThat(n.getStatus()).isEqualTo(EmailStatus.PENDING);
                assertThat(n.getNextAttemptAt()).isAfter(java.time.LocalDateTime.now());   // backoff scheduled
            } else {
                assertThat(n.getStatus()).isEqualTo(EmailStatus.FAILED);   // 1 attempt + 3 retries
            }
        }
        greenMail.start();

        mvc.perform(post("/api/email/notifications/" + id + "/retry").with(user("admin").roles("OWNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attempts").value(0));
        worker.processDue();
        assertThat(notificationRepository.findById(id).orElseThrow().getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(greenMail.getReceivedMessages()).hasSize(1);
    }

    @Test
    void concurrentWorkersClaimEachEmailExactlyOnce() throws Exception {
        tx.executeWithoutResult(st -> {
            for (int i = 0; i < 20; i++) {
                emailEvents.otp(userRepository.findByUsernameIgnoreCase("admin").orElseThrow(), "123456", 900_000 + i, 10);
            }
        });
        commit("update users set email = null where username = 'admin'");
        List<Long> ids = jdbc.queryForList("select id from email_notifications", Long.class);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<Integer>> claims = new ArrayList<>();
        for (Long id : ids) {
            for (String w : List.of("worker-A", "worker-B", "worker-C")) {
                Callable<Integer> c = () -> tx.execute(st -> notificationRepository.claim(id, w,
                        java.time.LocalDateTime.now(), java.time.LocalDateTime.now().plusMinutes(5)));
                claims.add(pool.submit(c));
            }
        }
        int total = 0;
        for (Future<Integer> f : claims) {
            total += f.get();
        }
        pool.shutdown();
        assertThat(total).isEqualTo(ids.size());   // every row claimed by exactly one worker
    }

    @Test
    void passwordResetFlowByEmail() throws Exception {
        commit("update users set email = 'admin@school.test' where username = 'admin'");
        try {
            postJson("/api/auth/forgot-password", Map.of("usernameOrEmail", "admin@school.test"))
                    .andExpect(status().isAccepted());
            postJson("/api/auth/forgot-password", Map.of("usernameOrEmail", "nobody-like-this"))
                    .andExpect(status().isAccepted());   // same answer, no email
            worker.processDue();
            MimeMessage[] received = greenMail.getReceivedMessages();
            assertThat(received).hasSize(1);
            String body = body(received[0]);
            Matcher m = Pattern.compile("reset-password\\?token=([A-Za-z0-9_-]{20,})").matcher(body);
            assertThat(m.find()).isTrue();
            String token = m.group(1);
            assertThat(body).contains("https://school.test/reset-password");

            postJson("/api/auth/reset-password", Map.of("token", token, "newPassword", "NewAdmin2026", "confirmPassword", "NewAdmin2026"))
                    .andExpect(status().isOk());
            postJson("/api/auth/login", Map.of("username", "admin", "password", "NewAdmin2026")).andExpect(status().isOk());
            postJson("/api/auth/reset-password", Map.of("token", token, "newPassword", "Other2026x", "confirmPassword", "Other2026x"))
                    .andExpect(status().isBadRequest());   // single use
        } finally {
            commit("update users set email = null, password = ? where username = 'admin'",
                    new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("Admin@12345"));
        }
    }

    @Test
    void forgotPasswordIsRateLimited() throws Exception {
        for (int i = 0; i < 3; i++) {
            postJson("/api/auth/forgot-password", Map.of("usernameOrEmail", "teacher")).andExpect(status().isAccepted());
        }
        postJson("/api/auth/forgot-password", Map.of("usernameOrEmail", "teacher"))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().exists("Retry-After"));
    }

    @Test
    void otpVerifiesEmailAddress() throws Exception {
        commit("update users set email = 'teacher@school.test', email_verified = false where username = 'teacher'");
        try {
            String token = json.readTree(postJson("/api/auth/login", Map.of("username", "teacher", "password", "Demo@12345"))
                    .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
            mvc.perform(post("/api/auth/otp/send").header("Authorization", "Bearer " + token)).andExpect(status().isAccepted());
            worker.processDue();
            String body = body(greenMail.getReceivedMessages()[0]);
            Matcher m = Pattern.compile("letter-spacing:6px[^>]*>(\\d{6})<").matcher(body);
            assertThat(m.find()).isTrue();
            String code = m.group(1);
            String wrong = code.equals("000000") ? "111111" : "000000";

            postJson("/api/auth/otp/verify", Map.of("code", wrong)).andExpect(status().isUnauthorized());   // needs token
            mvc.perform(post("/api/auth/otp/verify").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + wrong + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("4 attempt(s) left")));
            mvc.perform(post("/api/auth/otp/verify").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.emailVerified").value(true));
        } finally {
            commit("update users set email = null, email_verified = false where username = 'teacher'");
        }
    }

    private org.springframework.test.web.servlet.MvcResult teacherSignsIn() throws Exception {
        return mvc.perform(post("/login").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .param("username", "teacher").param("password", "Demo@12345")).andReturn();
    }

    @Test
    void userIsAskedToVerifyTheEmailAfterSigningIn() throws Exception {
        commit("update users set email = 'teacher@school.test', email_verified = false where username = 'teacher'");
        try {
            var signedIn = teacherSignsIn();
            assertThat(signedIn.getResponse().getRedirectedUrl()).isEqualTo("/profile/verify-email");
            var session = (org.springframework.mock.web.MockHttpSession) signedIn.getRequest().getSession();
            var csrf = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf();
            mvc.perform(get("/profile/verify-email").session(session)).andExpect(status().isOk());
            var sent = mvc.perform(post("/profile/email/send-code").session(session).with(csrf)).andReturn();
            assertThat(sent.getFlashMap().get("codeSent")).isEqualTo(true);
            worker.processDue();
            assertThat(greenMail.getReceivedMessages()[0].getAllRecipients()[0].toString()).contains("teacher@school.test");
            Matcher m = Pattern.compile("letter-spacing:6px[^>]*>(\\d{6})<").matcher(body(greenMail.getReceivedMessages()[0]));
            assertThat(m.find()).isTrue();
            String code = m.group(1);
            var wrong = mvc.perform(post("/profile/email/verify").session(session).with(csrf)
                    .param("code", code.equals("000000") ? "111111" : "000000")).andReturn();
            assertThat(wrong.getResponse().getRedirectedUrl()).isEqualTo("/profile/verify-email");
            assertThat(teacherSignsIn().getResponse().getRedirectedUrl()).isEqualTo("/profile/verify-email");
            var right = mvc.perform(post("/profile/email/verify").session(session).with(csrf).param("code", code)).andReturn();
            assertThat(right.getResponse().getRedirectedUrl()).isEqualTo("/profile");
            assertThat(teacherSignsIn().getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
        } finally {
            commit("update users set email = null, email_verified = false where username = 'teacher'");
        }
    }

    /** Without a real mail provider nobody is asked for a code that can never arrive. */
    @Test
    void nobodyIsAskedWhileEmailIsNotSetUp() throws Exception {
        tx.executeWithoutResult(s -> settingsService.update(MailProvider.LOG, null, null, null, true, true));
        commit("update users set email = 'teacher@school.test', email_verified = false where username = 'teacher'");
        try {
            var signedIn = teacherSignsIn();
            assertThat(signedIn.getResponse().getRedirectedUrl()).isEqualTo("/dashboard");
            var sent = mvc.perform(post("/profile/email/send-code").session((org.springframework.mock.web.MockHttpSession) signedIn.getRequest().getSession())
                    .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andReturn();
            assertThat(sent.getFlashMap().containsKey("codeSent")).isFalse();
            assertThat(sent.getFlashMap().containsKey("errorMessage")).isTrue();
        } finally {
            commit("update users set email = null, email_verified = false where username = 'teacher'");
        }
    }

    @Test
    void templateOverrideIsUsedAndDisabledTemplateIsSkipped() throws Exception {
        mvc.perform(put("/api/email/templates/ATTENDANCE_ABSENT").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Absence alert: {{studentName}}\",\"htmlBody\":\"<p>Custom {{studentName}}</p>\",\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.customised").value(true));
        Student s = studentWithParentEmail("ADM202600005", "custom@family.test");
        tx.executeWithoutResult(st -> emailEvents.studentAbsent(studentRepository.findWithDetailsById(s.getId()).orElseThrow(), LocalDate.now()));
        EmailNotification n = outbox().get(0);
        assertThat(n.getSubject()).isEqualTo("Absence alert: " + s.getFullName());
        assertThat(n.getHtmlBody()).contains("Custom " + s.getFullName());

        mvc.perform(put("/api/email/templates/EXAM_SCHEDULED").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"x\",\"htmlBody\":\"y\",\"enabled\":false}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/email/templates/PASSWORD_RESET").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"x\",\"htmlBody\":\"y\",\"enabled\":false}"))
                .andExpect(status().isBadRequest());   // security emails cannot be disabled
        mvc.perform(delete("/api/email/templates/ATTENDANCE_ABSENT").with(user("admin").roles("OWNER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void testEmailIsSentImmediatelyAndRecorded() throws Exception {
        mvc.perform(post("/api/email/test").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"to\":\"it@school.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        assertThat(outbox()).singleElement().satisfies(n -> {
            assertThat(n.getStatus()).isEqualTo(EmailStatus.SENT);
            assertThat(n.getTemplateKey()).isEqualTo(EmailTemplateType.TEST_EMAIL);
        });
    }

    @Test
    void adminApiStatsAndRoleChecks() throws Exception {
        mvc.perform(post("/api/email/send").with(user("admin").roles("OWNER")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"to\":\"plain@school.test\",\"subject\":\"Hello\",\"message\":\"Line 1\\nLine 2\"}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(get("/api/email/stats").with(user("admin").roles("OWNER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.PENDING").value(1));
        worker.processDue();
        assertThat(body(greenMail.getReceivedMessages()[0])).contains("Line 1");

        mvc.perform(get("/api/email/stats").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/email/stats")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/email/fee-reminders").with(user("acc").roles("ACCOUNTANT"))).andExpect(status().isOk());
    }

    @Test
    void emailsOfAnotherSchoolAreInvisible() throws Exception {
        commit("insert into schools (name, code, created_at, version, background_rotation_seconds) values ('Other School', 'OTHR', current_timestamp, 0, 8)");
        Long otherSchool = jdbc.queryForObject("select id from schools where code = 'OTHR'", Long.class);
        try {
            commit("insert into email_notifications (school_id, event_id, template_key, recipient_email, subject, text_body, status, "
                    + "attempts, max_attempts, next_attempt_at, created_at, version) values (?, 'X:1', 'GENERAL', 'x@other.test', 'Other', 'b', "
                    + "'FAILED', 4, 4, current_timestamp, current_timestamp, 0)", otherSchool);
            Long foreignId = jdbc.queryForObject("select id from email_notifications where school_id = ?", Long.class, otherSchool);
            mvc.perform(get("/api/email/notifications/" + foreignId).with(user("admin").roles("OWNER"))).andExpect(status().isNotFound());
            mvc.perform(post("/api/email/notifications/" + foreignId + "/retry").with(user("admin").roles("OWNER"))).andExpect(status().isNotFound());
            mvc.perform(get("/api/email/notifications").with(user("admin").roles("OWNER")))
                    .andExpect(jsonPath("$.totalElements").value(0));
            mvc.perform(post("/api/email/retry-failed").with(user("admin").roles("OWNER"))).andExpect(jsonPath("$.requeued").value(0));
        } finally {
            commit("delete from email_notifications where school_id = ?", otherSchool);
            commit("delete from schools where id = ?", otherSchool);
        }
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminPagesRender() throws Exception {
        mvc.perform(get("/email")).andExpect(status().isOk()).andExpect(view().name("email/dashboard"));
        mvc.perform(get("/email/settings")).andExpect(status().isOk()).andExpect(view().name("email/settings"));
        mvc.perform(get("/email/templates")).andExpect(status().isOk()).andExpect(view().name("email/templates"));
        mvc.perform(get("/email/templates/FEE_RECEIPT")).andExpect(status().isOk()).andExpect(view().name("email/template-form"));
        mvc.perform(post("/email/settings").with(csrf()).header("Referer", "http://localhost/email/settings")
                        .param("provider", "BREVO").param("fromEmail", "bad"))
                .andExpect(status().is3xxRedirection());   // invalid sender -> flash error, settings unchanged
        assertThat(settingsService.forSchool(jdbc.queryForObject("select min(id) from schools", Long.class)).getProvider())
                .isEqualTo(MailProvider.CUSTOM_SMTP);
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teachersCannotOpenEmailPages() throws Exception {
        mvc.perform(get("/email")).andExpect(status().isForbidden());
        mvc.perform(get("/email/settings")).andExpect(status().isForbidden());
    }

    /** Auto-commit is off (see application.properties), so a direct write needs a transaction to be kept. */
    private void commit(String sql, Object... args) {
        tx.executeWithoutResult(status -> jdbc.update(sql, args));
    }

    private static String body(jakarta.mail.internet.MimeMessage message) {
        return GreenMailUtil.getBody(message).replace("=\r\n", "").replace("=3D", "=");
    }
}
