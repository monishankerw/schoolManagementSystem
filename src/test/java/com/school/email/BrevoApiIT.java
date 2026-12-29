package com.school.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.enums.MailProvider;
import com.school.entity.enums.EmailTemplateType;
import com.school.service.OtpService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Brevo's REST API, played by a small server on this computer. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:brevo_api;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class BrevoApiIT {

    private static final String KEY = "xkeysib-test-only";
    private static final List<JsonNode> BODIES = new ArrayList<>();
    private static final List<String> KEYS = new ArrayList<>();
    private static volatile int answer = 201;
    private static volatile String answerBody = "{\"messageId\":\"<1@brevo>\"}";
    private static final HttpServer BREVO = start();

    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v3/smtp/email", exchange -> {
                BODIES.add(new ObjectMapper().readTree(exchange.getRequestBody().readAllBytes()));
                KEYS.add(exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("api-key"));
                byte[] bytes = answerBody.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(answer, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void brevo(DynamicPropertyRegistry r) {
        r.add("app.mail.brevo.api-url", () -> "http://127.0.0.1:" + BREVO.getAddress().getPort() + "/v3/smtp/email");
        r.add("app.mail.brevo.api-key", () -> KEY);
    }

    @AfterAll
    static void stop() {
        BREVO.stop(0);
    }

    @Autowired com.school.tenancy.SchoolDirectory schools;
    @Autowired EmailWorker worker;
    @Autowired EmailOutboxService outbox;
    @Autowired EmailSettingsService settings;
    @Autowired OtpService otp;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void reset() {
        BODIES.clear();
        KEYS.clear();
        answer = 201;
        answerBody = "{\"messageId\":\"<1@brevo>\"}";
        tx.executeWithoutResult(s -> jdbc.update("delete from email_notifications"));
        from("office@school.test");
    }

    private void from(String address) {
        tx.executeWithoutResult(s -> settings.update(MailProvider.BREVO, address, null, "reply@school.test", true, true));
    }

    private Map<String, Object> sendOne(boolean withFile) {
        tx.executeWithoutResult(s -> {
            EmailRequest r = EmailRequest.of("BREVO:" + System.nanoTime(), EmailTemplateType.GENERAL, "parent@school.test", "Parent")
                    .var("subject", "Welcome").var("messageHtml", "<p>Registration successful</p>");
            outbox.enqueue(withFile ? r.attachBytes("receipt.pdf", "application/pdf", new byte[]{1, 2, 3}) : r);
        });
        worker.processDue();
        return tx.execute(s -> jdbc.queryForMap("select status, attempts, last_error, provider_message_id from email_notifications"));
    }

    @Test
    void sendsTheEmailWithTheKeyAndAttachment(CapturedOutput log) {
        assertThat(otp.canSendEmail()).isTrue();
        Map<String, Object> row = sendOne(true);
        assertThat(row.get("status")).isEqualTo("SENT");
        assertThat(row.get("provider_message_id")).isEqualTo("<1@brevo>");
        assertThat(KEYS).containsExactly("POST " + KEY);
        JsonNode b = BODIES.get(0);
        assertThat(b.at("/sender/email").asText()).isEqualTo("office@school.test");
        assertThat(b.at("/sender/name").asText()).isEqualTo(schools.firstSchool().orElseThrow().name());
        assertThat(b.at("/to/0/email").asText()).isEqualTo("parent@school.test");
        assertThat(b.at("/replyTo/email").asText()).isEqualTo("reply@school.test");
        assertThat(b.get("subject").asText()).isEqualTo("Welcome");
        assertThat(b.get("htmlContent").asText()).contains("Registration successful");
        assertThat(b.at("/attachment/0/name").asText()).isEqualTo("receipt.pdf");
        assertThat(Base64.getDecoder().decode(b.at("/attachment/0/content").asText())).containsExactly(1, 2, 3);
        assertThat(log.getAll()).doesNotContain(KEY);
    }

    @Test
    void wrongKeyFailsAtOnceWithBrevosReason() {
        answer = 401;
        answerBody = "{\"code\":\"unauthorized\",\"message\":\"Key not found\"}";
        Map<String, Object> row = sendOne(false);
        assertThat(BODIES.get(0).has("attachment")).isFalse();
        assertThat(row.get("status")).isEqualTo("FAILED");
        assertThat(row.get("last_error").toString()).contains("401", "Key not found").doesNotContain(KEY);
    }

    @Test
    void troubleAtBrevoIsRetriedLater() {
        answer = 503;
        answerBody = "<html>down</html>";
        assertThat(sendOne(false).get("status")).isEqualTo("PENDING");
    }

    /** Otherwise people would wait for a code that can never be sent. */
    @Test
    void withoutASenderAddressEmailCountsAsNotSetUp() {
        from(null);
        assertThat(otp.canSendEmail()).isFalse();
    }
}
