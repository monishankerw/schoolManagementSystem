package com.school.service;

import com.school.config.AppProperties;
import com.school.dto.auth.FirstAccountForm;
import com.school.email.EmailOutboxService;
import com.school.email.EmailRequest;
import com.school.email.EmailSettingsService;
import com.school.entity.User;
import com.school.entity.enums.EmailTemplateType;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.security.PasswordPolicy;
import com.school.security.RateLimiter;
import com.school.tenancy.SchoolDirectory;
import com.school.tenancy.SchoolScope;
import com.school.utility.ReferenceGenerator;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * First-run pages: creates the first owner of the first school while no school has an account, and the administrator,
 * who adds schools, while there is none. Details first, then a 6-digit code sent to the email address. Nothing is saved
 * before the code is right.
 * <p>
 * An emailed code only proves that somebody can read the address they typed, so it must not be the only condition:
 * otherwise the first visitor of a new server could take it over. Therefore the pages work
 * <ul>
 *   <li>on the computer that runs the application, with any address, or</li>
 *   <li>from anywhere else only with the address set on the server (APP_ADMIN_EMAIL / APP_SUPER_ADMIN_EMAIL).</li>
 * </ul>
 */
@Service
public class FirstAccountService {

    public static final int CODE_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final Logger log = LoggerFactory.getLogger(FirstAccountService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> LOCAL_NAMES = Set.of("localhost", "127.0.0.1", "[::1]", "::1", "0:0:0:0:0:0:0:1");
    private static final List<String> PROXY_HEADERS = List.of("X-Real-IP", "X-Forwarded-For", "X-Forwarded-Host",
            "X-Forwarded-Proto", "Forwarded");

    public enum Kind {
        OWNER("first owner", RoleName.OWNER, "admin", "APP_ADMIN_EMAIL"),
        SUPER_ADMIN("Administrator", RoleName.SUPER_ADMIN, "superadmin", "APP_SUPER_ADMIN_EMAIL");

        private final String label;
        private final RoleName role;
        private final String suggestedUsername;
        private final String emailVariable;

        Kind(String label, RoleName role, String suggestedUsername, String emailVariable) {
            this.label = label;
            this.role = role;
            this.suggestedUsername = suggestedUsername;
            this.emailVariable = emailVariable;
        }

        public String getLabel() { return label; }
        public String getSuggestedUsername() { return suggestedUsername; }
        /** The setting that allows the page to be used from other computers. */
        public String getEmailVariable() { return emailVariable; }
    }

    /** What the verify page shows. */
    public static class Status {
        private final String email;
        private final boolean emailed;

        Status(String email, boolean emailed) {
            this.email = email;
            this.emailed = emailed;
        }

        public String getEmail() { return email; }
        /** False: email is not set up, the code is in the server log. */
        public boolean isEmailed() { return emailed; }
    }

    private static final class Pending {
        Kind kind;
        String fullName;
        String username;
        String email;
        String passwordHash;
        String code;
        boolean emailed;
        int attempts;
        LocalDateTime validUntil;
    }

    private final SchoolDirectory schools;
    private final UserService userService;
    private final AuditService auditService;
    private final EmailOutboxService outbox;
    private final OtpService otpService;
    private final RateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final TransactionTemplate tx;
    /** By a random id that only the browser (or API client) that sent the details knows. */
    private final Map<String, Pending> pending = new HashMap<>();

    public FirstAccountService(SchoolDirectory schools, UserService userService, AuditService auditService,
                             EmailOutboxService outbox, OtpService otpService, RateLimiter rateLimiter,
                             PasswordEncoder passwordEncoder, AppProperties properties,
                             PlatformTransactionManager transactionManager) {
        this.schools = schools;
        this.userService = userService;
        this.auditService = auditService;
        this.outbox = outbox;
        this.otpService = otpService;
        this.rateLimiter = rateLimiter;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void announce() {
        if (isRequired(Kind.OWNER)) {
            log.warn("No school has an account yet. Create the first owner in the browser at /setup.");
        }
        if (isRequired(Kind.SUPER_ADMIN)) {
            log.warn("No Administrator account exists yet (it adds schools). Create it in the browser at /setup/admin.");
        }
    }

    public boolean isRequired(Kind kind) {
        return kind == Kind.SUPER_ADMIN ? !schools.superAdminExists()
                : !schools.anySchoolUser() && !schools.activeSchools().isEmpty();   // else the administrator adds or resumes one
    }

    /** Whether this visitor may use the page at all. */
    public boolean isAllowedFrom(Kind kind, HttpServletRequest request) {
        return isThisComputer(request) || configuredEmail(kind) != null;
    }

    /**
     * The remote address alone can be forged with X-Forwarded-For from inside the network, so the connection must also
     * have arrived on the loopback interface, for a local name (no DNS rebinding) and not through a proxy.
     */
    static boolean isThisComputer(HttpServletRequest request) {
        return LOCAL_NAMES.contains(request.getRemoteAddr()) && LOCAL_NAMES.contains(request.getLocalAddr())
                && LOCAL_NAMES.contains(request.getServerName())
                && PROXY_HEADERS.stream().allMatch(h -> request.getHeader(h) == null);
    }

    /** Remembers the details and sends the code. @return the id needed to finish */
    public synchronized String begin(Kind kind, FirstAccountForm form, HttpServletRequest request) {
        requireOpen(kind);
        String email = form.getEmail().trim();
        if (!isThisComputer(request)) {
            rateLimiter.check("setup:ip:" + kind + ":" + request.getRemoteAddr(), 10, Duration.ofHours(1),
                    "Too many attempts. Please try again later.");
            if (!email.equalsIgnoreCase(configuredEmail(kind))) {
                log.warn("Refused to create the {} account from {}: not the address in {}", kind.label, request.getRemoteAddr(), kind.emailVariable);
                throw new BusinessException("Use the email address that is set on the server.");
            }
        }
        if (!EmailSettingsService.isValidEmail(email)) {
            throw new BusinessException("Enter a valid email address.");
        }
        if (!form.isPasswordConfirmed()) {
            throw new BusinessException("Passwords do not match.");
        }
        PasswordPolicy.require(form.getPassword());
        Pending p = new Pending();
        p.kind = kind;
        p.fullName = form.getFullName().trim();
        p.username = form.getUsername().trim();
        p.email = email;
        p.passwordHash = passwordEncoder.encode(form.getPassword());
        send(p);
        pending.values().removeIf(old -> old.validUntil.isBefore(LocalDateTime.now().minusHours(1)));
        String id = UUID.randomUUID().toString();
        pending.put(id, p);
        return id;
    }

    /** Null when the id is unknown, for example after a restart: the details must be entered again. */
    public synchronized Status status(Kind kind, String id) {
        Pending p = id == null ? null : pending.get(id);
        return p == null || p.kind != kind ? null : new Status(p.email, p.emailed);
    }

    public synchronized void resend(Kind kind, String id) {
        requireOpen(kind);
        send(find(kind, id));
    }

    /** Creates the account. Synchronized until the commit, so two submissions cannot both succeed. */
    public synchronized User finish(Kind kind, String id, String code) {
        requireOpen(kind);
        Pending p = find(kind, id);
        if (p.validUntil.isBefore(LocalDateTime.now())) {
            throw new BusinessException("The code has expired. Send a new code.");
        }
        if (p.attempts >= MAX_ATTEMPTS) {
            throw new BusinessException("Too many wrong attempts. Send a new code.");
        }
        String given = code == null ? "" : code.replaceAll("\\s", "");
        if (!MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), p.code.getBytes(StandardCharsets.UTF_8))) {
            p.attempts++;
            int left = MAX_ATTEMPTS - p.attempts;
            throw new BusinessException(left > 0 ? "Incorrect code. " + left + " attempt(s) left."
                    : "Too many wrong attempts. Send a new code.");
        }
        // The school must be chosen before the transaction starts.
        User created = SchoolScope.call(schoolId(kind), () -> tx.execute(status -> {
            User u = userService.createSelfRegisteredAccount(p.username, p.fullName, p.email, kind.role,
                    ReferenceGenerator.randomPassword(16));   // replaced at once by the hash of the chosen password
            u.setPassword(p.passwordHash);
            u.setEmailVerified(p.emailed);   // a code read in the log proves nothing about the address
            auditService.log("SETUP", "User", u.getId(), "Account '" + u.getUsername() + "' created (" + kind.label + ")");
            return u;
        }));
        pending.values().removeIf(other -> other.kind == kind);
        log.info("Account '{}' created ({}); this setup page is now closed", created.getUsername(), kind.label);
        return created;
    }

    private void send(Pending p) {
        rateLimiter.check("setup:send:" + p.kind, 5, Duration.ofMinutes(10),
                "Too many codes requested. Please wait a few minutes before asking for another code.");
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        boolean canSend = SchoolScope.call(schoolId(p.kind), otpService::canSendEmail);
        if (canSend) {
            SchoolScope.run(schoolId(p.kind), () -> tx.executeWithoutResult(status -> outbox.enqueue(
                    EmailRequest.of("SETUP:" + UUID.randomUUID(), EmailTemplateType.OTP_VERIFICATION, p.email, p.fullName)
                            .var("otp", code).var("expiresInMinutes", CODE_MINUTES))));
        } else {
            log.warn("\n\n  Email is not set up, so the code for the new account ({}) is shown here:\n\n      {}\n",
                    p.kind.label, code);
        }
        p.code = code;
        p.emailed = canSend;
        p.attempts = 0;
        p.validUntil = LocalDateTime.now().plusMinutes(CODE_MINUTES);
    }

    private Pending find(Kind kind, String id) {
        Pending p = id == null ? null : pending.get(id);
        if (p == null || p.kind != kind) {
            throw new BusinessException("Please enter the details again.");
        }
        return p;
    }

    private void requireOpen(Kind kind) {
        if (!isRequired(kind)) {
            throw new BusinessException("Setup is already complete. Sign in with the existing account.");
        }
    }

    private String configuredEmail(Kind kind) {
        String email = kind == Kind.SUPER_ADMIN ? properties.getSuperAdmin().getEmail() : properties.getBootstrap().getAdminEmail();
        return StringUtils.hasText(email) ? email.trim() : null;
    }

    private Long schoolId(Kind kind) {
        return (kind == Kind.SUPER_ADMIN ? schools.platform() : ownersSchool()).id();
    }

    /** The first one that is not paused: nobody can sign in to a paused school. */
    private SchoolDirectory.Info ownersSchool() {
        return schools.activeSchools().stream().findFirst()
                .orElseThrow(() -> new BusinessException("Every school is paused. The administrator has to resume one first."));
    }

    /** The sign-in address of the school that the first owner belongs to, so that nobody has to know its code. */
    public String ownersSignInPath() {
        return "/school/" + org.springframework.web.util.UriUtils.encodePathSegment(ownersSchool().code(), java.nio.charset.StandardCharsets.UTF_8) + "/login";
    }
}
