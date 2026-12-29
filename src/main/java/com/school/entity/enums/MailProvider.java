package com.school.entity.enums;

/**
 * Supported delivery channels. Host/port/TLS presets live here; usernames and passwords always come from
 * environment variables (see AppProperties.Mail) and are never stored in the database.
 */
public enum MailProvider {
    LOG("Development: log only (nothing is delivered)", null, 0, false),
    GMAIL("Gmail SMTP", "smtp.gmail.com", 587, true),
    BREVO("Brevo", "smtp-relay.brevo.com", 587, true),
    AMAZON_SES("Amazon SES SMTP", null, 587, true),
    CUSTOM_SMTP("Custom SMTP server", null, 0, false);

    private final String label;
    private final String defaultHost;
    private final int defaultPort;
    private final boolean startTls;

    MailProvider(String label, String defaultHost, int defaultPort, boolean startTls) {
        this.label = label;
        this.defaultHost = defaultHost;
        this.defaultPort = defaultPort;
        this.startTls = startTls;
    }

    public String getLabel() {
        return label;
    }

    public String getDefaultHost() {
        return defaultHost;
    }

    public int getDefaultPort() {
        return defaultPort;
    }

    public boolean isStartTls() {
        return startTls;
    }
}
