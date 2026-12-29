package com.school.entity;

import com.school.entity.enums.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Attachment: stored bytes, or a reference rendered to PDF at send time (see AttachmentRenderer). */
@Entity
@Table(name = "email_attachments", indexes = @Index(name = "idx_email_attachment_notification", columnList = "notification_id"))
public class EmailAttachment extends SchoolEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false)
    private EmailNotification notification;

    @Column(nullable = false, length = 200)
    private String fileName;

    @Column(nullable = false, length = 100)
    private String contentType;

    /** FEE_RECEIPT, REPORT_CARD, SALARY_SLIP when generated at send time. */
    @Column(length = 30)
    private String sourceType;

    @Column(length = 100)
    private String sourceRef;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(length = Integer.MAX_VALUE)
    private byte[] content;

    public EmailNotification getNotification() {
        return notification;
    }

    public void setNotification(EmailNotification notification) {
        this.notification = notification;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public void setSourceRef(String sourceRef) {
        this.sourceRef = sourceRef;
    }

    public byte[] getContent() {
        return content;
    }

    public void setContent(byte[] content) {
        this.content = content;
    }
}
