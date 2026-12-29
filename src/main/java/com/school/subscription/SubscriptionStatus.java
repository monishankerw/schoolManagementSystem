package com.school.subscription;

import com.school.entity.Subscription;
import com.school.entity.enums.SubscriptionPlan;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Read-only view of a subscription for pages and the API (a class with getters so JSP EL can read it). */
public class SubscriptionStatus {

    private final SubscriptionPlan plan;
    private final int trialLimit;
    private final int loginsUsed;
    private final long totalLogins;
    private final LocalDateTime expiresAt;
    private final LocalDateTime activatedAt;
    private final boolean enforced;
    private final boolean activationAvailable;

    public SubscriptionStatus(Subscription s, boolean enforced, boolean activationAvailable) {
        this.plan = s.getPlan();
        this.trialLimit = s.getTrialLoginLimit();
        this.loginsUsed = s.getLoginsUsed();
        this.totalLogins = s.getTotalLogins();
        this.expiresAt = s.getExpiresAt();
        this.activatedAt = s.getActivatedAt();
        this.enforced = enforced;
        this.activationAvailable = activationAvailable;
    }

    public SubscriptionPlan getPlan() { return plan; }
    public int getTrialLimit() { return trialLimit; }
    public int getLoginsUsed() { return loginsUsed; }
    public long getTotalLogins() { return totalLogins; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getActivatedAt() { return activatedAt; }
    public boolean isEnforced() { return enforced; }
    public boolean isActivationAvailable() { return activationAvailable; }

    public boolean isTrial() {
        return plan == SubscriptionPlan.TRIAL;
    }

    /** A paid plan that has not expired. */
    public boolean isPaidActive() {
        return plan != SubscriptionPlan.TRIAL && expiresAt != null && expiresAt.isAfter(LocalDateTime.now());
    }

    public int getTrialRemaining() {
        return isTrial() ? Math.max(0, trialLimit - loginsUsed) : 0;
    }

    public int getTrialPercentUsed() {
        return trialLimit == 0 ? 100 : Math.min(100, loginsUsed * 100 / trialLimit);
    }

    /** New logins are refused (trial used up, or paid plan expired). */
    public boolean isBlocked() {
        return !isPaidActive() && getTrialRemaining() == 0;
    }

    public long getDaysLeft() {
        return expiresAt == null ? 0 : Math.max(0, ChronoUnit.DAYS.between(LocalDateTime.now(), expiresAt));
    }

    public String getExpiresOn() {
        return expiresAt == null ? null : expiresAt.toLocalDate().toString();
    }
}
