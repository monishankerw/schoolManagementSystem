package com.school.service;

import com.school.repository.UserRepository;
import com.school.security.SecurityUser;
import com.school.subscription.SubscriptionService;
import com.school.subscription.SubscriptionStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Per-user figures shown around every page, read together in one short transaction. */
@Service
public class PageHeaderService {

    public record Header(long unreadNotifications, String photoUrl, SubscriptionStatus subscription) {
    }

    private final UserRepository users;
    private final SubscriptionService subscriptionService;

    public PageHeaderService(UserRepository users, SubscriptionService subscriptionService) {
        this.users = users;
        this.subscriptionService = subscriptionService;
    }

    @Transactional
    public Header forUser(SecurityUser user) {
        // The administrator's account is not visible while working in a school: no row then.
        Object[] row = users.findHeader(user.getId()).stream().findFirst().orElse(new Object[]{null, 0L});
        return new Header((Long) row[1], (String) row[0],
                user.hasRole("OWNER") ? subscriptionService.currentStatus() : null);
    }
}
