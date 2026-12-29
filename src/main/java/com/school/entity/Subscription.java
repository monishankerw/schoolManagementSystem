package com.school.entity;

import com.school.entity.enums.SubscriptionPlan;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** A school's subscription: trial login allowance, or a paid plan valid until {@code expiresAt}. */
@Entity
@Table(name = "subscriptions")
public class Subscription extends BaseEntity {

    @Column(nullable = false, unique = true)
    private Long schoolId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private SubscriptionPlan plan = SubscriptionPlan.TRIAL;

    @Column(nullable = false)
    private Integer trialLoginLimit = 10;

    @Column(nullable = false)
    private Integer loginsUsed = 0;

    @Column(nullable = false)
    private Long totalLogins = 0L;

    private LocalDateTime expiresAt;

    private LocalDateTime activatedAt;

    public Long getSchoolId() {
        return schoolId;
    }

    public void setSchoolId(Long schoolId) {
        this.schoolId = schoolId;
    }

    public SubscriptionPlan getPlan() {
        return plan;
    }

    public void setPlan(SubscriptionPlan plan) {
        this.plan = plan;
    }

    public Integer getTrialLoginLimit() {
        return trialLoginLimit;
    }

    public void setTrialLoginLimit(Integer trialLoginLimit) {
        this.trialLoginLimit = trialLoginLimit;
    }

    public Integer getLoginsUsed() {
        return loginsUsed;
    }

    public void setLoginsUsed(Integer loginsUsed) {
        this.loginsUsed = loginsUsed;
    }

    public Long getTotalLogins() {
        return totalLogins;
    }

    public void setTotalLogins(Long totalLogins) {
        this.totalLogins = totalLogins;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(LocalDateTime activatedAt) {
        this.activatedAt = activatedAt;
    }
}
