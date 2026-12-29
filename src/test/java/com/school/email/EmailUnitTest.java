package com.school.email;

import com.school.config.AppProperties;
import com.school.exception.RateLimitExceededException;
import com.school.security.RateLimiter;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailUnitTest {

    @Test
    void escapedAndRawPlaceholders() {
        String out = EmailTemplateRenderer.render("<p>Hi {{name}}</p>{{{table}}}{{missing}}",
                Map.of("name", "<script>x</script> & Co", "table", "<table><tr><td>1</td></tr></table>"));
        assertThat(out).contains("&lt;script&gt;x&lt;/script&gt; &amp; Co").contains("<table><tr><td>1</td></tr></table>")
                .doesNotContain("{{");
    }

    @Test
    void subjectsArePlainSingleLine() {
        assertThat(EmailTemplateRenderer.renderSubject("Receipt {{no}}\r\nBcc: evil@x.com", Map.of("no", "R-1")))
                .isEqualTo("Receipt R-1 Bcc: evil@x.com").doesNotContain("\n");
    }

    @Test
    void textAlternativeKeepsLinksAndStructure() {
        String text = EmailTemplateRenderer.htmlToText("<p>Hello &amp; welcome</p><p><a href=\"https://s.test/x\">Open</a></p>");
        assertThat(text).isEqualTo("Hello & welcome\nOpen (https://s.test/x)");
    }

    @Test
    void userTextIsEscapedWithLineBreaks() {
        assertThat(EmailTemplateRenderer.paragraphs("a<b\nc")).isEqualTo("a&lt;b<br>c");
    }

    @Test
    void exponentialBackoffWithJitter() {
        AppProperties props = new AppProperties();
        props.getMail().setBackoffBaseSeconds(60);
        EmailWorker worker = new EmailWorker(null, null, null, null, props,
                new org.springframework.transaction.support.AbstractPlatformTransactionManager() {
                    @Override protected Object doGetTransaction() { return new Object(); }
                    @Override protected void doBegin(Object t, org.springframework.transaction.TransactionDefinition d) { }
                    @Override protected void doCommit(org.springframework.transaction.support.DefaultTransactionStatus s) { }
                    @Override protected void doRollback(org.springframework.transaction.support.DefaultTransactionStatus s) { }
                });
        for (int attempt = 1; attempt <= 3; attempt++) {
            long expected = 60L * (1L << (attempt - 1));
            Duration d = worker.backoff(attempt);
            assertThat(d.toMillis()).isBetween((long) (expected * 800), (long) (expected * 1200));
        }
    }

    @Test
    void permanentErrorsAreRecognised() throws Exception {
        assertThat(EmailWorker.isPermanent(new MailSendException("x", new AddressException("bad")))).isTrue();
        SendFailedException invalid = new SendFailedException("550", null, new jakarta.mail.Address[0],
                new jakarta.mail.Address[0], new jakarta.mail.Address[]{new InternetAddress("a@b.test")});
        assertThat(EmailWorker.isPermanent(invalid)).isTrue();
        assertThat(EmailWorker.isPermanent(new MailSendException("Connection refused"))).isFalse();
    }

    @Test
    void rateLimiterSlidingWindow() {
        RateLimiter limiter = new RateLimiter();
        for (int i = 0; i < 3; i++) {
            limiter.check("k", 3, Duration.ofMinutes(1), "slow down");
        }
        assertThatThrownBy(() -> limiter.check("k", 3, Duration.ofMinutes(1), "slow down"))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(e -> assertThat(((RateLimitExceededException) e).getRetryAfterSeconds()).isBetween(1L, 60L));
        limiter.check("other", 3, Duration.ofMinutes(1), "slow down");   // keys are independent
    }

    @Test
    void emailValidation() {
        assertThat(EmailSettingsService.isValidEmail("parent.name+1@school.co.in")).isTrue();
        assertThat(EmailSettingsService.isValidEmail("not-an-email")).isFalse();
        assertThat(EmailSettingsService.isValidEmail("a@b.c\r\nBcc: x@y.z")).isFalse();
        assertThat(EmailSettingsService.isValidEmail(null)).isFalse();
    }
}
