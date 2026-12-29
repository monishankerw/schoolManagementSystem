package com.school.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** Application-specific settings bound from {@code app.*} properties (backed by environment variables). */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Bootstrap bootstrap = new Bootstrap();
    private final SuperAdmin superAdmin = new SuperAdmin();
    private final Library library = new Library();
    private final Jwt jwt = new Jwt();
    private final Mail mail = new Mail();
    private final SubscriptionConfig subscription = new SubscriptionConfig();

    public SubscriptionConfig getSubscription() {
        return subscription;
    }

    /** Free trial and license-key settings. Keys are Ed25519 in base64 DER (see docs/SUBSCRIPTION.md). */
    public static class SubscriptionConfig {
        /** When false, logins are counted but never blocked (development and most tests). */
        private boolean enforce = true;
        private int trialLogins = 10;
        /** Vendor's public key (X.509/SPKI, base64 DER): verifies license keys. Required to activate. */
        private String licensePublicKey;
        /** Vendor's private key (PKCS#8, base64 DER): only on the vendor's own instance, to issue keys. */
        private String licensePrivateKey;
        /** Shared secret for the vendor key-issuing endpoint (header X-Vendor-Token). */
        private String vendorToken;

        public boolean isEnforce() { return enforce; }
        public void setEnforce(boolean v) { this.enforce = v; }
        public int getTrialLogins() { return trialLogins; }
        public void setTrialLogins(int v) { this.trialLogins = v; }
        public String getLicensePublicKey() { return licensePublicKey; }
        public void setLicensePublicKey(String v) { this.licensePublicKey = v; }
        public String getLicensePrivateKey() { return licensePrivateKey; }
        public void setLicensePrivateKey(String v) { this.licensePrivateKey = v; }
        public String getVendorToken() { return vendorToken; }
        public void setVendorToken(String v) { this.vendorToken = v; }
    }
    /** Public base URL used in email links, e.g. https://school.example.com */
    private String baseUrl = "http://localhost:8080";

    public Mail getMail() {
        return mail;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** SMTP credentials per provider (environment variables only) and outbox worker tuning. */
    public static class Mail {
        /** Provider used when a school has no saved settings yet: LOG, GMAIL, BREVO, AMAZON_SES, CUSTOM_SMTP. */
        private String defaultProvider = "LOG";
        private String defaultFromEmail;
        private String defaultFromName;
        private final Smtp gmail = new Smtp();
        private final Brevo brevo = new Brevo();
        private final Smtp ses = new Smtp();
        private final Smtp custom = new Smtp();
        private String sesRegion = "ap-south-1";
        private boolean workerEnabled = true;
        private long workerIntervalMs = 15000;
        private int batchSize = 20;
        private int maxRetries = 3;
        private long backoffBaseSeconds = 60;
        private int lockMinutes = 5;
        private int ratePerMinute = 30;
        private int connectTimeoutMs = 10000;

        public String getDefaultProvider() { return defaultProvider; }
        public void setDefaultProvider(String v) { this.defaultProvider = v; }
        public String getDefaultFromEmail() { return defaultFromEmail; }
        public void setDefaultFromEmail(String v) { this.defaultFromEmail = v; }
        public String getDefaultFromName() { return defaultFromName; }
        public void setDefaultFromName(String v) { this.defaultFromName = v; }
        public Smtp getGmail() { return gmail; }
        public Brevo getBrevo() { return brevo; }
        public Smtp getSes() { return ses; }
        public Smtp getCustom() { return custom; }
        public String getSesRegion() { return sesRegion; }
        public void setSesRegion(String v) { this.sesRegion = v; }
        public boolean isWorkerEnabled() { return workerEnabled; }
        public void setWorkerEnabled(boolean v) { this.workerEnabled = v; }
        public long getWorkerIntervalMs() { return workerIntervalMs; }
        public void setWorkerIntervalMs(long v) { this.workerIntervalMs = v; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int v) { this.batchSize = v; }
        public int getMaxRetries() { return maxRetries; }
        public void setMaxRetries(int v) { this.maxRetries = v; }
        public long getBackoffBaseSeconds() { return backoffBaseSeconds; }
        public void setBackoffBaseSeconds(long v) { this.backoffBaseSeconds = v; }
        public int getLockMinutes() { return lockMinutes; }
        public void setLockMinutes(int v) { this.lockMinutes = v; }
        public int getRatePerMinute() { return ratePerMinute; }
        public void setRatePerMinute(int v) { this.ratePerMinute = v; }
        public int getConnectTimeoutMs() { return connectTimeoutMs; }
        public void setConnectTimeoutMs(int v) { this.connectTimeoutMs = v; }
    }

    /** Host/port are only used by CUSTOM_SMTP (presets cover Gmail, Brevo and SES). */
    /** Brevo's REST API when an API key is set, otherwise its SMTP relay. */
    public static class Brevo extends Smtp {
        private String apiUrl = "https://api.brevo.com/v3/smtp/email";
        private String apiKey;

        public String getApiUrl() { return apiUrl; }
        public void setApiUrl(String v) { this.apiUrl = v; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String v) { this.apiKey = v; }

        public boolean usesApi() {
            return apiKey != null && !apiKey.isBlank();
        }
    }

    public static class Smtp {
        private String host;
        private int port;
        private String username;
        private String password;
        private boolean startTls = true;
        private boolean ssl;

        public String getHost() { return host; }
        public void setHost(String v) { this.host = v; }
        public int getPort() { return port; }
        public void setPort(int v) { this.port = v; }
        public String getUsername() { return username; }
        public void setUsername(String v) { this.username = v; }
        public String getPassword() { return password; }
        public void setPassword(String v) { this.password = v; }
        public boolean isStartTls() { return startTls; }
        public void setStartTls(boolean v) { this.startTls = v; }
        public boolean isSsl() { return ssl; }
        public void setSsl(boolean v) { this.ssl = v; }

        public boolean hasCredentials() {
            return username != null && !username.isBlank() && password != null && !password.isBlank();
        }
    }
    private final Registration registration = new Registration();

    public Jwt getJwt() {
        return jwt;
    }

    public Registration getRegistration() {
        return registration;
    }

    /** JSON Web Token settings for the REST API. */
    public static class Jwt {
        /** HMAC-SHA256 key, at least 32 bytes (env JWT_SECRET). A random key is generated when empty. */
        private String secret;
        private String issuer = "smartschool-erp";
        private long accessTokenMinutes = 30;
        private long refreshTokenDays = 7;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public long getAccessTokenMinutes() {
            return accessTokenMinutes;
        }

        public void setAccessTokenMinutes(long accessTokenMinutes) {
            this.accessTokenMinutes = accessTokenMinutes;
        }

        public long getRefreshTokenDays() {
            return refreshTokenDays;
        }

        public void setRefreshTokenDays(long refreshTokenDays) {
            this.refreshTokenDays = refreshTokenDays;
        }
    }

    /** Self-registration of parent and student portal accounts. Off: only the owner creates accounts. */
    public static class Registration {
        private boolean enabled = false;
        /** Public Register page where anyone can ask for an account; the owner approves. */
        private boolean requestsEnabled = false;

        /** Public page where a new owner registers a new, separate school, confirmed by a code sent by email. */
        private boolean ownersEnabled = true;

        public boolean isOwnersEnabled() {
            return ownersEnabled;
        }

        public void setOwnersEnabled(boolean ownersEnabled) {
            this.ownersEnabled = ownersEnabled;
        }

        public boolean isRequestsEnabled() {
            return requestsEnabled;
        }

        public void setRequestsEnabled(boolean requestsEnabled) {
            this.requestsEnabled = requestsEnabled;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public SuperAdmin getSuperAdmin() {
        return superAdmin;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public Library getLibrary() {
        return library;
    }

    /** First-run owner account and optional demo logins. */
    /** First administrator login (adds and pauses schools), created at startup when there is none and a password is set. */
    public static class SuperAdmin {
        private String username = "superadmin";
        private String password;
        private String email;

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    public static class Bootstrap {
        private String adminUsername = "admin";
        private String adminPassword;
        private String adminEmail;
        private boolean demoUsers;
        private String demoPassword;

        public String getAdminUsername() {
            return adminUsername;
        }

        public void setAdminUsername(String adminUsername) {
            this.adminUsername = adminUsername;
        }

        public String getAdminPassword() {
            return adminPassword;
        }

        public void setAdminPassword(String adminPassword) {
            this.adminPassword = adminPassword;
        }

        public String getAdminEmail() {
            return adminEmail;
        }

        public void setAdminEmail(String adminEmail) {
            this.adminEmail = adminEmail;
        }

        public boolean isDemoUsers() {
            return demoUsers;
        }

        public void setDemoUsers(boolean demoUsers) {
            this.demoUsers = demoUsers;
        }

        public String getDemoPassword() {
            return demoPassword;
        }

        public void setDemoPassword(String demoPassword) {
            this.demoPassword = demoPassword;
        }
    }

    /** Library rules. */
    public static class Library {
        private int loanDays = 14;
        private BigDecimal finePerDay = new BigDecimal("2.00");
        private int maxBooksPerBorrower = 3;

        public int getLoanDays() {
            return loanDays;
        }

        public void setLoanDays(int loanDays) {
            this.loanDays = loanDays;
        }

        public BigDecimal getFinePerDay() {
            return finePerDay;
        }

        public void setFinePerDay(BigDecimal finePerDay) {
            this.finePerDay = finePerDay;
        }

        public int getMaxBooksPerBorrower() {
            return maxBooksPerBorrower;
        }

        public void setMaxBooksPerBorrower(int maxBooksPerBorrower) {
            this.maxBooksPerBorrower = maxBooksPerBorrower;
        }
    }
}
