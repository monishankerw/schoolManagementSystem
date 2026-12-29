package com.school.entity;

import com.school.entity.enums.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Per-school mail settings (credentials are environment variables, never stored here). */
@Entity
@Table(name = "email_settings")
public class EmailSettings extends BaseEntity {

    @Column(nullable = false, unique = true)
    private Long schoolId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private MailProvider provider = MailProvider.LOG;

    @Column(length = 150)
    private String fromEmail;

    @Column(length = 150)
    private String fromName;

    @Column(length = 150)
    private String replyTo;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false)
    private boolean feeRemindersEnabled = true;

    public Long getSchoolId() {
        return schoolId;
    }

    public void setSchoolId(Long schoolId) {
        this.schoolId = schoolId;
    }

    public MailProvider getProvider() {
        return provider;
    }

    public void setProvider(MailProvider provider) {
        this.provider = provider;
    }

    public String getFromEmail() {
        return fromEmail;
    }

    public void setFromEmail(String fromEmail) {
        this.fromEmail = fromEmail;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public String getReplyTo() {
        return replyTo;
    }

    public void setReplyTo(String replyTo) {
        this.replyTo = replyTo;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isFeeRemindersEnabled() {
        return feeRemindersEnabled;
    }

    public void setFeeRemindersEnabled(boolean feeRemindersEnabled) {
        this.feeRemindersEnabled = feeRemindersEnabled;
    }
}
