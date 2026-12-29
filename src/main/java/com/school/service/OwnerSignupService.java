package com.school.service;

import com.school.config.AppProperties;
import com.school.dto.SchoolRegistrationForm;
import com.school.email.EmailOutboxService;
import com.school.email.EmailRequest;
import com.school.email.EmailSettingsService;
import com.school.entity.enums.EmailTemplateType;
import com.school.exception.BusinessException;
import com.school.security.PasswordPolicy;
import com.school.security.RateLimiter;
import com.school.tenancy.PlatformService;
import com.school.tenancy.SchoolDirectory;
import com.school.tenancy.SchoolScope;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Public sign-up of a new owner. It always creates a new, separate school with its own first owner and never adds
 * anybody to an existing one. Details first, then a 6-digit code sent to the email address; nothing is saved before the
 * code is right.
 */
@Service
public class OwnerSignupService {

    public static final int CODE_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_PENDING = 1000;
    private static final Logger log = LoggerFactory.getLogger(OwnerSignupService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final class Pending {
        SchoolRegistrationForm form;   // without the password
        String passwordHash;
        String code;
        boolean emailed;
        int attempts;
        LocalDateTime validUntil;
    }

    private final PlatformService platform;
    private final SchoolDirectory schools;
    private final EmailOutboxService outbox;
    private final OtpService otpService;
    private final RateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final TransactionTemplate tx;
    /** By a random id kept in the visitor's session. */
    private final Map<String, Pending> pending = new HashMap<>();

    public OwnerSignupService(PlatformService platform, SchoolDirectory schools, EmailOutboxService outbox, OtpService otpService,
                              RateLimiter rateLimiter, PasswordEncoder passwordEncoder, AppProperties properties,
                              PlatformTransactionManager transactionManager) {
        this.platform = platform;
        this.schools = schools;
        this.outbox = outbox;
        this.otpService = otpService;
        this.rateLimiter = rateLimiter;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public boolean isEnabled() {
        return properties.getRegistration().isOwnersEnabled();
    }

    /** Remembers the details and sends the code. @return the id needed to finish */
    public synchronized String begin(SchoolRegistrationForm form, HttpServletRequest request) {
        requireOpen();
        String email = form.getAdminEmail() == null ? "" : form.getAdminEmail().trim();
        if (!EmailSettingsService.isValidEmail(email)) {
            throw new BusinessException("Enter a valid email address.");
        }
        if (!StringUtils.hasText(form.getAdminPassword())) {
            throw new BusinessException("Choose a password.");
        }
        PasswordPolicy.require(form.getAdminPassword());
        rateLimiter.check("signup:ip:" + request.getRemoteAddr(), 10, Duration.ofHours(1), "Too many attempts. Please try again later.");
        pending.values().removeIf(old -> old.validUntil.isBefore(LocalDateTime.now().minusHours(1)));
        if (pending.size() >= MAX_PENDING) {
            throw new BusinessException("Too many people are registering right now. Please try again later.");
        }
        Pending p = new Pending();
        p.passwordHash = passwordEncoder.encode(form.getAdminPassword());
        form.setAdminEmail(email);
        form.setAdminPassword(null);
        form.setConfirmPassword(null);
        p.form = form;
        send(p, request);
        String id = UUID.randomUUID().toString();
        pending.put(id, p);
        return id;
    }

    /** Null when the id is unknown, for example after a restart: the details must be entered again. */
    public synchronized FirstAccountService.Status status(String id) {
        Pending p = id == null ? null : pending.get(id);
        return p == null ? null : new FirstAccountService.Status(p.form.getAdminEmail(), p.emailed);
    }

    public synchronized void resend(String id, HttpServletRequest request) {
        requireOpen();
        send(find(id), request);
    }

    /** Creates the school and its owner. @return the school's own sign-in address */
    public synchronized String finish(String id, String code) {
        requireOpen();
        Pending p = find(id);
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
            throw new BusinessException(left > 0 ? "Incorrect code. " + left + " attempt(s) left." : "Too many wrong attempts. Send a new code.");
        }
        // The scope must be chosen before the transaction starts. The audit entry goes to the administrator.
        PlatformService.NewSchool created = SchoolScope.call(schools.platform().id(),
                () -> platform.addForOwner(p.form, p.passwordHash, p.emailed));   // a code read in the log proves nothing
        schools.invalidate();
        pending.remove(id);
        log.info("New school {} registered by its owner", created.code());
        return "/school/" + UriUtils.encodePathSegment(created.code(), StandardCharsets.UTF_8) + "/login";
    }

    private void send(Pending p, HttpServletRequest request) {
        String email = p.form.getAdminEmail();
        rateLimiter.check("signup:send:" + email.toLowerCase(Locale.ROOT), 5, Duration.ofMinutes(15),
                "Too many codes requested. Please wait a few minutes before asking for another code.");
        rateLimiter.check("signup:send", 200, Duration.ofHours(1), "Too many codes requested. Please try again later.");
        Long sender = schools.platform().id();
        boolean canSend = SchoolScope.call(sender, otpService::canSendEmail);
        // Only for trying it out on the own computer is the code shown in the log; a visitor from outside gets an email or nothing.
        if (!canSend && !FirstAccountService.isThisComputer(request)) {
            throw new BusinessException("Registration is not available yet: the server cannot send emails.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        if (canSend) {
            SchoolScope.run(sender, () -> tx.executeWithoutResult(status -> outbox.enqueue(
                    EmailRequest.of("SIGNUP:" + UUID.randomUUID(), EmailTemplateType.OTP_VERIFICATION, email, p.form.getAdminName().trim())
                            .var("otp", code).var("expiresInMinutes", CODE_MINUTES))));
        } else {
            log.warn("\n\n  Email is not set up, so the code for the new account (owner) is shown here:\n\n      {}\n", code);
        }
        p.code = code;
        p.emailed = canSend;
        p.attempts = 0;
        p.validUntil = LocalDateTime.now().plusMinutes(CODE_MINUTES);
    }

    private Pending find(String id) {
        Pending p = id == null ? null : pending.get(id);
        if (p == null) {
            throw new BusinessException("Please enter the details again.");
        }
        return p;
    }

    private void requireOpen() {
        if (!isEnabled()) {
            throw new BusinessException("Registration is closed. Please contact the administrator.");
        }
    }
}
