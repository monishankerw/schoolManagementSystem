package com.school.entity;

import com.school.entity.enums.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Outbox row: one email to one recipient, written in the business transaction and delivered by EmailWorker. */
@Entity
@Table(name = "email_notifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_email_event", columnNames = {"school_id", "event_id"}),
        indexes = {
                @Index(name = "idx_email_due", columnList = "status, next_attempt_at"),
                @Index(name = "idx_email_school_status", columnList = "school_id, status, created_at")
        })
public class EmailNotification extends BaseEntity {

    @Column(nullable = false)
    private Long schoolId;

    /** Deduplication key, e.g. FEE_RECEIPT:42. The same event never produces two emails. */
    @Column(nullable = false, length = 150)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "template_key", nullable = false, length = 40)
    private EmailTemplateType templateKey;

    @Column(nullable = false, length = 150)
    private String recipientEmail;

    @Column(length = 150)
    private String recipientName;

    @Column(nullable = false, length = 250)
    private String subject;

    /** MEDIUMTEXT (16 MB) on MySQL; validated by MySqlMappingTest. */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String htmlBody;

    /** MEDIUMTEXT (16 MB) on MySQL; validated by MySqlMappingTest. */
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String textBody;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private EmailStatus status = EmailStatus.PENDING;

    @Column(nullable = false)
    private Integer attempts = 0;

    @Column(nullable = false)
    private Integer maxAttempts = 4;

    @Column(nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(length = 100)
    private String lockedBy;

    private LocalDateTime lockedUntil;

    @Column(length = 1000)
    private String lastError;

    private LocalDateTime sentAt;

    @Column(length = 250)
    private String providerMessageId;

    @Column(length = 60)
    private String relatedEntity;

    private Long relatedId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    public int getRetriesUsed() {
        return Math.max(0, attempts - 1);
    }

    public Long getSchoolId() {
        return schoolId;
    }

    public void setSchoolId(Long schoolId) {
        this.schoolId = schoolId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public EmailTemplateType getTemplateKey() {
        return templateKey;
    }

    public void setTemplateKey(EmailTemplateType templateKey) {
        this.templateKey = templateKey;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public void setRecipientEmail(String recipientEmail) {
        this.recipientEmail = recipientEmail;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getHtmlBody() {
        return htmlBody;
    }

    public void setHtmlBody(String htmlBody) {
        this.htmlBody = htmlBody;
    }

    public String getTextBody() {
        return textBody;
    }

    public void setTextBody(String textBody) {
        this.textBody = textBody;
    }

    public EmailStatus getStatus() {
        return status;
    }

    public void setStatus(EmailStatus status) {
        this.status = status;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public void setAttempts(Integer attempts) {
        this.attempts = attempts;
    }

    public Integer getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(Integer maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public LocalDateTime getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void setNextAttemptAt(LocalDateTime nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    public String getLockedBy() {
        return lockedBy;
    }

    public void setLockedBy(String lockedBy) {
        this.lockedBy = lockedBy;
    }

    public LocalDateTime getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(LocalDateTime lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }

    public String getProviderMessageId() {
        return providerMessageId;
    }

    public void setProviderMessageId(String providerMessageId) {
        this.providerMessageId = providerMessageId;
    }

    public String getRelatedEntity() {
        return relatedEntity;
    }

    public void setRelatedEntity(String relatedEntity) {
        this.relatedEntity = relatedEntity;
    }

    public Long getRelatedId() {
        return relatedId;
    }

    public void setRelatedId(Long relatedId) {
        this.relatedId = relatedId;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }
}
