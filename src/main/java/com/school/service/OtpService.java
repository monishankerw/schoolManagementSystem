package com.school.service;

import com.school.tenancy.CurrentSchool;
import com.school.email.EmailSettingsService;
import com.school.email.MailSenderFactory;
import com.school.entity.EmailSettings;
import com.school.entity.enums.MailProvider;
import com.school.email.EmailEvents;
import com.school.entity.OtpCode;
import com.school.entity.User;
import com.school.entity.enums.OtpPurpose;
import com.school.exception.BusinessException;
import com.school.repository.OtpCodeRepository;
import com.school.repository.UserRepository;
import com.school.security.CurrentUserService;
import com.school.security.RateLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 6-digit codes sent by email, to confirm an address or to sign in without a password. Only a salted SHA-256 is stored.
 * A code is valid for 5 minutes, takes 5 guesses and works once; a new one replaces it and can be requested after a minute.
 */
@Service
public class OtpService {

    public static final int EXPIRY_MINUTES = 5;
    public static final int RESEND_SECONDS = 60;
    public static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpCodeRepository otpRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final EmailEvents emailEvents;
    private final RateLimiter rateLimiter;
    private final AuditService auditService;
    private final EmailSettingsService emailSettings;
    private final MailSenderFactory mailSenders;
    private final CurrentSchool currentSchool;

    public OtpService(OtpCodeRepository otpRepository, UserRepository userRepository, CurrentUserService currentUserService,
                      EmailEvents emailEvents, RateLimiter rateLimiter, AuditService auditService,
                      EmailSettingsService emailSettings, MailSenderFactory mailSenders, CurrentSchool currentSchool) {
        this.currentSchool = currentSchool;
        this.emailSettings = emailSettings;
        this.mailSenders = mailSenders;
        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.emailEvents = emailEvents;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
    }

    /** Whether this school can really send emails; with the LOG provider a code would never arrive. */
    @Transactional(readOnly = true)
    public boolean canSendEmail() {
        EmailSettings s = emailSettings.current();
        return s.isEnabled() && s.getProvider() != MailProvider.LOG && mailSenders.isConfigured(s.getProvider())
                && (StringUtils.hasText(s.getFromEmail()) || StringUtils.hasText(mailSenders.defaultFrom(s.getProvider())));
    }

    /** True when the user should be asked to confirm the address after signing in. */
    @Transactional(readOnly = true)
    public boolean isVerificationDue(Long userId) {
        return userRepository.findById(userId)
                .filter(u -> StringUtils.hasText(u.getEmail()) && !u.isEmailVerified()).isPresent() && canSendEmail();
    }

    /** Sends an email-verification code to the signed-in user's email address. */
    @Transactional
    public void sendEmailVerification() {
        User user = currentUserService.requireCurrentUser();
        if (!StringUtils.hasText(user.getEmail())) {
            throw new BusinessException("Add an email address to your account first (ask the office).");
        }
        if (user.isEmailVerified()) {
            throw new BusinessException("Your email address is already verified.");
        }
        if (!canSendEmail()) {
            throw new BusinessException("The office has not set up email sending yet, so no code can be sent.");
        }
        limitSending("verify:" + user.getId());
        send(user, OtpPurpose.EMAIL_VERIFICATION);
        auditService.log("OTP_SENT", "User", user.getId(), "Email verification code sent");
    }

    /** Same limits for every key, so an unknown address behaves exactly like a registered one. */
    private void limitSending(String key) {
        rateLimiter.check("otp:gap:" + key, 1, Duration.ofSeconds(RESEND_SECONDS),
                "A code was requested less than a minute ago. Please wait before asking for another one.");
        rateLimiter.check("otp:send:" + key, 5, Duration.ofMinutes(30),
                "Too many codes requested. Please try again later.");
    }

    private void send(User user, OtpPurpose purpose) {
        otpRepository.invalidate(user.getId(), purpose, LocalDateTime.now());
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        byte[] saltBytes = new byte[16];
        RANDOM.nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        OtpCode otp = new OtpCode();
        otp.setUser(user);
        otp.setPurpose(purpose);
        otp.setSalt(salt);
        otp.setCodeHash(hash(salt, code));
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        otp.setAttempts(0);
        otp = otpRepository.save(otp);
        emailEvents.otp(user, code, otp.getId(), EXPIRY_MINUTES);
    }

    // ---------- Sign in with a code ----------

    /**
     * Emails a sign-in code to the account with this address in the current school. Says nothing when there is none:
     * the answer must not reveal which addresses are registered.
     */
    @Transactional
    public void sendLoginCode(String email, String clientIp) {
        rateLimiter.check("otp:ip:" + clientIp, 20, Duration.ofMinutes(15), "Too many codes requested. Please try again later.");
        if (!canSendEmail()) {
            throw new BusinessException("Signing in with an email code is not available here. Use your password.");
        }
        String address = normalize(email);
        limitSending("login:" + currentSchool.idOrNull() + ":" + address);
        userRepository.findByEmailIgnoreCase(address).filter(u -> u.isEnabled() && !u.isLocked()).ifPresent(user -> {
            send(user, OtpPurpose.LOGIN);
            auditService.log("OTP_SENT", "User", user.getId(), "Sign-in code sent");
        });
    }

    /** The user when the code is right; empty for every kind of failure. The code cannot be used again. */
    @Transactional
    public java.util.Optional<User> checkLoginCode(String email, String code) {
        String address = normalize(email);
        rateLimiter.check("otp:login:" + currentSchool.idOrNull() + ":" + address, 10, Duration.ofMinutes(10),
                "Too many attempts. Please wait a few minutes.");
        User user = userRepository.findByEmailIgnoreCase(address).orElse(null);
        if (user == null) {
            return java.util.Optional.empty();
        }
        OtpCode otp = current(user, OtpPurpose.LOGIN);
        if (otp == null || otp.getAttempts() >= MAX_ATTEMPTS) {
            return java.util.Optional.empty();
        }
        if (!matches(otp, code)) {
            otp.setAttempts(otp.getAttempts() + 1);
            return java.util.Optional.empty();
        }
        otp.setConsumedAt(LocalDateTime.now());
        user.setEmailVerified(true);   // only the owner of the mailbox can know the code
        return java.util.Optional.of(user);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private OtpCode current(User user, OtpPurpose purpose) {
        return otpRepository.findFirstByUserIdAndPurposeAndConsumedAtIsNullOrderByIdDesc(user.getId(), purpose)
                .filter(o -> o.getExpiresAt().isAfter(LocalDateTime.now())).orElse(null);
    }

    private static boolean matches(OtpCode otp, String code) {
        String typed = code == null ? "" : code.replaceAll("\\s", "");
        return MessageDigest.isEqual(hash(otp.getSalt(), typed).getBytes(StandardCharsets.UTF_8),
                otp.getCodeHash().getBytes(StandardCharsets.UTF_8));
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public void verifyEmail(String code) {
        User user = currentUserService.requireCurrentUser();
        rateLimiter.check("otp:verify:" + user.getId(), 10, Duration.ofMinutes(10),
                "Too many attempts. Please wait a few minutes.");
        OtpCode otp = current(user, OtpPurpose.EMAIL_VERIFICATION);
        if (otp == null) {
            throw new BusinessException("The code has expired. Request a new code.");
        }
        if (otp.getAttempts() >= MAX_ATTEMPTS) {
            otp.setConsumedAt(LocalDateTime.now());
            throw new BusinessException("Too many wrong attempts. Request a new code.");
        }
        if (!matches(otp, code)) {
            otp.setAttempts(otp.getAttempts() + 1);
            int left = MAX_ATTEMPTS - otp.getAttempts();
            throw new BusinessException(left > 0 ? "Incorrect code. " + left + " attempt(s) left."
                    : "Too many wrong attempts. Request a new code.");
        }
        otp.setConsumedAt(LocalDateTime.now());
        user.setEmailVerified(true);
        userRepository.save(user);
        auditService.log("EMAIL_VERIFIED", "User", user.getId(), "Email address verified with OTP");
    }

    static String hash(String salt, String code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((salt + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
