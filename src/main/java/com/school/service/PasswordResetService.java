package com.school.service;

import com.school.entity.enums.TokenPurpose;
import com.school.tenancy.CurrentSchool;
import com.school.email.EmailEvents;
import com.school.entity.PasswordResetToken;
import com.school.entity.User;
import com.school.exception.BusinessException;
import com.school.repository.PasswordResetTokenRepository;
import com.school.repository.UserRepository;
import com.school.security.PasswordPolicy;
import com.school.security.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Forgot-password flow. A random 256-bit token is emailed as a link; only its SHA-256 hash is stored. Tokens expire
 * after 30 minutes, work once, and requesting a new one invalidates older ones. Responses never reveal whether an
 * account exists, and requests are rate limited per IP and per identifier.
 */
@Service
public class PasswordResetService {

    public static final int TOKEN_MINUTES = 30;
    public static final int ACTIVATION_HOURS = 48;
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailEvents emailEvents;
    private final RateLimiter rateLimiter;
    private final AuditService auditService;
    private final CurrentSchool currentSchool;
    private final com.school.security.UserSessions sessions;

    public PasswordResetService(UserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder, EmailEvents emailEvents, RateLimiter rateLimiter,
                                AuditService auditService, CurrentSchool currentSchool,
                                com.school.security.UserSessions sessions) {
        this.sessions = sessions;
        this.currentSchool = currentSchool;
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailEvents = emailEvents;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
    }

    /** Always completes silently for unknown users (no account enumeration). */
    @Transactional
    public void requestReset(String usernameOrEmail, String clientIp) {
        String id = usernameOrEmail == null ? "" : usernameOrEmail.trim().toLowerCase();
        rateLimiter.check("pwreset:ip:" + clientIp, 10, Duration.ofMinutes(15),
                "Too many password reset requests. Please try again later.");
        rateLimiter.check("pwreset:id:" + currentSchool.idOrNull() + ":" + id, 3, Duration.ofMinutes(15),
                "Too many password reset requests for this account. Please try again later.");
        if (id.isEmpty()) {
            return;
        }
        User user = userRepository.findByUsernameIgnoreCase(id)
                .or(() -> userRepository.findByEmailIgnoreCase(id))
                .orElse(null);
        if (user == null || !user.isEnabled() || !StringUtils.hasText(user.getEmail())) {
            log.info("Password reset requested for an unknown account or one without an email address");
            return;
        }
        PasswordResetToken t = newToken(user, TokenPurpose.RESET, LocalDateTime.now().plusMinutes(TOKEN_MINUTES), clientIp);
        emailEvents.passwordReset(user, t.getRawToken(), t.getId(), TOKEN_MINUTES);
        auditService.log("PASSWORD_RESET_REQUEST", "User", user.getId(), "Reset link emailed");
    }

    /**
     * Emails the person of a new account a link to choose the first password. Works once and expires; the temporary
     * password the office hands out keeps working for people without email.
     */
    @Transactional
    public boolean sendActivation(User user) {
        return sendActivation(user, user.getEmail());
    }

    /** To an address of the person's record: members of a family may share one, but only one account can own it. */
    @Transactional
    public boolean sendActivation(User user, String address) {
        if (!StringUtils.hasText(address)) {
            return false;
        }
        PasswordResetToken t = newToken(user, TokenPurpose.ACTIVATION, LocalDateTime.now().plusHours(ACTIVATION_HOURS), null);
        emailEvents.accountActivation(user, address.trim(), t.getRawToken(), t.getId(), ACTIVATION_HOURS);
        return true;
    }

    private PasswordResetToken newToken(User user, TokenPurpose purpose, LocalDateTime expiresAt, String clientIp) {
        tokenRepository.invalidateForUser(user.getId(), LocalDateTime.now());
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        PasswordResetToken t = new PasswordResetToken();
        t.setUser(user);
        t.setTokenHash(sha256(token));
        t.setPurpose(purpose);
        t.setExpiresAt(expiresAt);
        t.setRequestedIp(clientIp);
        t = tokenRepository.save(t);
        t.setRawToken(token);
        return t;
    }

    @Transactional(readOnly = true)
    public boolean isValid(String token) {
        return findUsable(token) != null;
    }

    /** True when the link belongs to a new account, for the wording of the page. */
    @Transactional(readOnly = true)
    public boolean isActivation(String token) {
        PasswordResetToken t = findUsable(token);
        return t != null && t.getPurpose() == TokenPurpose.ACTIVATION;
    }

    @Transactional
    public void resetPassword(String token, String newPassword, String confirmPassword) {
        PasswordResetToken t = findUsable(token);
        if (t == null) {
            throw new BusinessException("This reset link is invalid or has expired. Request a new one.");
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new BusinessException("Passwords do not match.");
        }
        PasswordPolicy.require(newPassword);
        User user = t.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setEmailVerified(true);   // the link was sent to this address
        userRepository.flush();
        userRepository.unlock(user.getId());
        sessions.end(user.getId());
        tokenRepository.invalidateForUser(user.getId(), LocalDateTime.now());
        auditService.log("PASSWORD_RESET", "User", user.getId(), "Password reset with emailed link");
    }

    private PasswordResetToken findUsable(String token) {
        if (!StringUtils.hasText(token) || token.length() > 100) {
            return null;
        }
        return tokenRepository.findByTokenHash(sha256(token.trim()))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .filter(t -> t.getUser().isEnabled())
                .orElse(null);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
