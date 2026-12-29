package com.school.email;

import com.school.entity.enums.EmailTemplateType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What to send: template, recipient, variables, deduplication key and attachments. */
public final class EmailRequest {

    private final String eventId;
    private final EmailTemplateType type;
    private final String toEmail;
    private final String toName;
    private final Map<String, String> vars = new LinkedHashMap<>();
    private final List<AttachmentSpec> attachments = new ArrayList<>();
    private String relatedEntity;
    private Long relatedId;

    private EmailRequest(String eventId, EmailTemplateType type, String toEmail, String toName) {
        this.eventId = eventId;
        this.type = type;
        this.toEmail = toEmail;
        this.toName = toName;
    }

    public static EmailRequest of(String eventId, EmailTemplateType type, String toEmail, String toName) {
        return new EmailRequest(eventId, type, toEmail, toName);
    }

    public EmailRequest var(String name, Object value) {
        vars.put(name, value == null ? "" : value.toString());
        return this;
    }

    public EmailRequest related(String entity, Long id) {
        this.relatedEntity = entity;
        this.relatedId = id;
        return this;
    }

    /** PDF generated from the current data when the email is sent (keeps the outbox small, avoids cycles). */
    public EmailRequest attachGenerated(String fileName, String sourceType, String sourceRef) {
        attachments.add(new AttachmentSpec(fileName, "application/pdf", sourceType, sourceRef, null));
        return this;
    }

    public EmailRequest attachBytes(String fileName, String contentType, byte[] content) {
        attachments.add(new AttachmentSpec(fileName, contentType, null, null, content));
        return this;
    }

    public String getEventId() { return eventId; }
    public EmailTemplateType getType() { return type; }
    public String getToEmail() { return toEmail; }
    public String getToName() { return toName; }
    public Map<String, String> getVars() { return vars; }
    public List<AttachmentSpec> getAttachments() { return attachments; }
    public String getRelatedEntity() { return relatedEntity; }
    public Long getRelatedId() { return relatedId; }

    public record AttachmentSpec(String fileName, String contentType, String sourceType, String sourceRef, byte[] content) {
    }
}
