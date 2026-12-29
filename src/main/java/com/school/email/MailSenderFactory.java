package com.school.email;

import com.school.config.AppProperties;
import com.school.entity.enums.MailProvider;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds a {@link JavaMailSenderImpl} per provider from presets plus credentials taken from environment variables.
 * Credentials are never stored in the database or shown in the UI.
 */
@Component
public class MailSenderFactory {

    private final AppProperties.Mail config;
    private final Map<MailProvider, JavaMailSenderImpl> cache = new ConcurrentHashMap<>();

    public MailSenderFactory(AppProperties properties) {
        this.config = properties.getMail();
    }

    /**
     * Status of one provider's configuration for the settings page (no secret values). A class with getters rather
     * than a record, because JSP EL 5 cannot read record components as properties.
     */
    public static final class ProviderStatus {
        private final MailProvider provider;
        private final String host;
        private final int port;
        private final boolean configured;
        private final List<String> envVars;
        private final String username;

        public ProviderStatus(MailProvider provider, String host, int port, boolean configured, List<String> envVars,
                              String username) {
            this.provider = provider;
            this.host = host;
            this.port = port;
            this.configured = configured;
            this.envVars = envVars;
            this.username = username;
        }

        public MailProvider getProvider() { return provider; }
        public String getHost() { return host; }
        public int getPort() { return port; }
        public boolean isConfigured() { return configured; }
        public List<String> getEnvVars() { return envVars; }
        public String getUsername() { return username; }
    }

    public JavaMailSenderImpl sender(MailProvider provider) {
        if (provider == MailProvider.LOG) {
            throw new IllegalStateException("LOG provider does not use SMTP");
        }
        return cache.computeIfAbsent(provider, this::build);
    }

    /** Address used as From when the school has not configured one. */
    public String defaultFrom(MailProvider provider) {
        AppProperties.Smtp smtp = credentials(provider);
        return smtp != null && StringUtils.hasText(smtp.getUsername()) && smtp.getUsername().contains("@")
                ? smtp.getUsername() : config.getDefaultFromEmail();
    }

    /** Brevo is called over HTTPS instead of SMTP as soon as an API key is set. */
    public boolean usesBrevoApi(MailProvider p) {
        return p == MailProvider.BREVO && config.getBrevo().usesApi();
    }

    public List<ProviderStatus> statuses() {
        List<ProviderStatus> list = new ArrayList<>();
        for (MailProvider p : MailProvider.values()) {
            AppProperties.Smtp smtp = credentials(p);
            boolean configured = switch (p) {
                case LOG -> true;
                case CUSTOM_SMTP -> StringUtils.hasText(config.getCustom().getHost());
                case BREVO -> config.getBrevo().usesApi() || smtp.hasCredentials();
                default -> smtp.hasCredentials();
            };
            list.add(new ProviderStatus(p, host(p), port(p), configured, envVars(p),
                    smtp == null ? null : maskUser(smtp.getUsername())));
        }
        return list;
    }

    public boolean isConfigured(MailProvider p) {
        return statuses().stream().filter(s -> s.getProvider() == p).findFirst().map(ProviderStatus::isConfigured).orElse(false);
    }

    private JavaMailSenderImpl build(MailProvider p) {
        AppProperties.Smtp smtp = credentials(p);
        if (!isConfigured(p)) {
            throw new IllegalStateException(p.getLabel() + " is not configured. Set " + String.join(", ", envVars(p))
                    + " and restart the application.");
        }
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host(p));
        sender.setPort(port(p));
        sender.setDefaultEncoding("UTF-8");
        boolean auth = smtp.hasCredentials();
        if (auth) {
            sender.setUsername(smtp.getUsername());
            sender.setPassword(smtp.getPassword());
        }
        boolean startTls = p == MailProvider.CUSTOM_SMTP ? smtp.isStartTls() : p.isStartTls();
        boolean ssl = p == MailProvider.CUSTOM_SMTP && smtp.isSsl();
        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", ssl ? "smtps" : "smtp");
        props.put("mail.smtp.auth", String.valueOf(auth));
        props.put("mail.smtp.starttls.enable", String.valueOf(startTls));
        props.put("mail.smtp.starttls.required", String.valueOf(startTls && p != MailProvider.CUSTOM_SMTP));
        props.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        props.put("mail.smtp.connectiontimeout", String.valueOf(config.getConnectTimeoutMs()));
        props.put("mail.smtp.timeout", String.valueOf(config.getConnectTimeoutMs()));
        props.put("mail.smtp.writetimeout", String.valueOf(config.getConnectTimeoutMs()));
        return sender;
    }

    private AppProperties.Smtp credentials(MailProvider p) {
        return switch (p) {
            case GMAIL -> config.getGmail();
            case BREVO -> config.getBrevo();
            case AMAZON_SES -> config.getSes();
            case CUSTOM_SMTP -> config.getCustom();
            case LOG -> null;
        };
    }

    private String host(MailProvider p) {
        if (usesBrevoApi(p)) {
            return java.net.URI.create(config.getBrevo().getApiUrl().trim()).getHost();
        }
        return switch (p) {
            case AMAZON_SES -> "email-smtp." + config.getSesRegion() + ".amazonaws.com";
            case CUSTOM_SMTP -> config.getCustom().getHost();
            default -> p.getDefaultHost();
        };
    }

    private int port(MailProvider p) {
        if (usesBrevoApi(p)) {
            return 443;
        }
        return p == MailProvider.CUSTOM_SMTP ? config.getCustom().getPort() : p.getDefaultPort();
    }

    private static List<String> envVars(MailProvider p) {
        return switch (p) {
            case GMAIL -> List.of("MAIL_GMAIL_USERNAME", "MAIL_GMAIL_APP_PASSWORD");
            case BREVO -> List.of("BREVO_API_KEY");
            case AMAZON_SES -> List.of("MAIL_SES_SMTP_USERNAME", "MAIL_SES_SMTP_PASSWORD", "MAIL_SES_REGION");
            case CUSTOM_SMTP -> List.of("MAIL_SMTP_HOST", "MAIL_SMTP_PORT", "MAIL_SMTP_USERNAME", "MAIL_SMTP_PASSWORD");
            case LOG -> List.of();
        };
    }

    private static String maskUser(String user) {
        if (!StringUtils.hasText(user)) {
            return null;
        }
        int at = user.indexOf('@');
        String head = at > 0 ? user.substring(0, at) : user;
        String shown = head.length() <= 2 ? head.charAt(0) + "*" : head.substring(0, 2) + "***";
        return at > 0 ? shown + user.substring(at) : shown;
    }

    /** For tests: forget cached senders after configuration changes. */
    public void clearCache() {
        cache.clear();
    }
}
