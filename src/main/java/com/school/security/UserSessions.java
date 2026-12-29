package com.school.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/** Ends the browser sessions of an account that was disabled, deleted, or got a new password or role. */
@Component
public class UserSessions {

    private final SessionRegistry registry;

    public UserSessions(SessionRegistry registry) {
        this.registry = registry;
    }

    /** The next click opens the sign-in page. Sessions on other servers end with their own time limit. */
    public void end(Long userId) {
        registry.getAllPrincipals().stream()
                .filter(p -> p instanceof SecurityUser u && u.getId().equals(userId))
                .forEach(p -> registry.getAllSessions(p, false).forEach(SessionInformation::expireNow));
    }
}
