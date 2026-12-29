package com.school.entity;

import com.school.entity.enums.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** A school's customised version of a built-in {@link EmailTemplateType}. */
@Entity
@Table(name = "email_templates", uniqueConstraints =
        @UniqueConstraint(name = "uk_email_template", columnNames = {"school_id", "template_key"}))
public class EmailTemplate extends BaseEntity {

    @Column(nullable = false)
    private Long schoolId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "template_key", nullable = false, length = 40)
    private EmailTemplateType templateKey;

    @Column(nullable = false, length = 200)
    private String subject;

    /** MEDIUMTEXT (16 MB) on MySQL; validated by MySqlMappingTest. */
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String htmlBody;

    @Column(nullable = false)
    private boolean enabled = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    public Long getSchoolId() {
        return schoolId;
    }

    public void setSchoolId(Long schoolId) {
        this.schoolId = schoolId;
    }

    public EmailTemplateType getTemplateKey() {
        return templateKey;
    }

    public void setTemplateKey(EmailTemplateType templateKey) {
        this.templateKey = templateKey;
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

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public User getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(User updatedBy) {
        this.updatedBy = updatedBy;
    }
}
