package com.school.email;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Sends one email through Brevo's REST API (POST /v3/smtp/email). The API key is never logged or put in a message. */
@Component
public class BrevoApiClient {

    private static final Set<String> LOCAL = Set.of("localhost", "127.0.0.1");

    /** An answer other than 2xx. Permanent errors (wrong key, unknown sender, bad address) are not retried. */
    public static class BrevoApiException extends RuntimeException {
        private final boolean permanent;

        BrevoApiException(String message, boolean permanent) {
            super(message);
            this.permanent = permanent;
        }

        public boolean isPermanent() { return permanent; }
    }

    public record File(String name, byte[] content) {
    }

    private final AppProperties.Mail config;
    private final ObjectMapper json;
    private final HttpClient http;

    public BrevoApiClient(AppProperties properties, ObjectMapper json) {
        this.config = properties.getMail();
        this.json = json;
        // Redirects are not followed: the key must not travel to another address.
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(config.getConnectTimeoutMs()))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    /** @return Brevo's message id */
    public String send(String fromEmail, String fromName, String replyTo, String toEmail, String toName, String subject,
                       String html, String text, String eventId, List<File> files) {
        String key = config.getBrevo().getApiKey().trim();
        if (key.startsWith("xsmtpsib-")) {
            throw new BrevoApiException("BREVO_API_KEY holds an SMTP key. Create an API key in Brevo under SMTP & API > API Keys.", true);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", person(fromEmail, StringUtils.hasText(fromName) ? fromName : fromEmail));
        body.put("to", List.of(person(toEmail, toName)));
        if (StringUtils.hasText(replyTo)) {
            body.put("replyTo", person(replyTo, null));
        }
        body.put("subject", subject);
        if (StringUtils.hasText(html)) {
            body.put("htmlContent", html);
        }
        if (StringUtils.hasText(text)) {
            body.put("textContent", text);
        }
        body.put("headers", Map.of("X-SmartSchool-Event-Id", eventId));
        if (!files.isEmpty()) {
            List<Map<String, String>> list = new ArrayList<>();
            files.forEach(f -> list.add(Map.of("name", f.name(), "content", Base64.getEncoder().encodeToString(f.content()))));
            body.put("attachment", list);
        }
        HttpResponse<String> response;
        try {
            response = http.send(HttpRequest.newBuilder(address()).timeout(Duration.ofMillis(2L * config.getConnectTimeoutMs()))
                    .header("api-key", key).header("Content-Type", "application/json").header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),
                    HttpResponse.BodyHandlers.ofString());
        } catch (JsonProcessingException e) {
            throw new BrevoApiException("The email could not be prepared for Brevo", true);
        } catch (IOException e) {
            throw new BrevoApiException("Brevo could not be reached: " + e.getClass().getSimpleName(), false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BrevoApiException("Sending was interrupted", false);
        }
        int status = response.statusCode();
        JsonNode answer = read(response.body());
        if (status / 100 == 2) {
            return answer.path("messageId").asText("brevo-accepted");
        }
        // 402 no credits left, 408/429 try later, 5xx trouble at Brevo: worth another attempt.
        boolean retry = status == 402 || status == 408 || status == 429 || status >= 500;
        throw new BrevoApiException("Brevo answered " + status + ": " + answer.path("message").asText("no details"), !retry);
    }

    private URI address() {
        URI uri = URI.create(config.getBrevo().getApiUrl().trim());
        if (!"https".equals(uri.getScheme()) && !LOCAL.contains(uri.getHost())) {
            throw new BrevoApiException("app.mail.brevo.api-url must start with https://", true);
        }
        return uri;
    }

    private JsonNode read(String body) {
        try {
            JsonNode node = json.readTree(body == null || body.isBlank() ? "{}" : body);
            return node == null ? json.createObjectNode() : node;
        } catch (JsonProcessingException e) {
            return json.createObjectNode();
        }
    }

    private static Map<String, String> person(String email, String name) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("email", email);
        if (StringUtils.hasText(name)) {
            p.put("name", name);
        }
        return p;
    }
}
