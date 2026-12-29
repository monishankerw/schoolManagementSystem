package com.school.security;

import com.school.repository.UserRepository;
import com.school.service.AuditService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * Locks an account for a while after several wrong passwords. Runs in its own transaction, because the sign-in that
 * failed is rolled back. The visitor sees the same message in every case, so nobody learns which accounts exist.
 */
@Component
public class LoginFailureListener {

    private final UserRepository users;
    private final AuditService auditService;
    private final TransactionTemplate newTx;
    private final int limit;
    private final int minutes;

    public LoginFailureListener(UserRepository users, AuditService auditService, PlatformTransactionManager transactions,
                                @Value("${app.security.max-failed-logins:5}") int limit,
                                @Value("${app.security.lock-minutes:15}") int minutes) {
        this.users = users;
        this.auditService = auditService;
        this.newTx = new TransactionTemplate(transactions);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.limit = limit;
        this.minutes = minutes;
    }

    @EventListener
    public void onWrongPassword(AuthenticationFailureBadCredentialsEvent event) {
        if (!(event.getAuthentication().getPrincipal() instanceof String name) || name.isBlank() || name.length() > 60) {
            return;   // bearer tokens and nonsense
        }
        String username = name.trim();
        newTx.executeWithoutResult(s -> {
            LocalDateTime now = LocalDateTime.now();
            if (users.countFailedLogin(username, limit, now.plusMinutes(minutes), now) == 0) {
                return;
            }
            users.findByUsernameIgnoreCase(username).filter(u -> u.isLocked()).ifPresent(u -> auditService.log(
                    "ACCOUNT_LOCKED", "User", u.getId(), limit + " wrong passwords: locked for " + minutes + " minutes"));
        });
    }
}
