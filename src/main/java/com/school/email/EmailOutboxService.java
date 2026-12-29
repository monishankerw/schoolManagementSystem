package com.school.email;

import com.school.config.AppProperties;
import com.school.entity.EmailAttachment;
import com.school.entity.EmailNotification;
import com.school.entity.EmailSettings;
import com.school.entity.School;
import com.school.entity.enums.EmailStatus;
import com.school.repository.EmailAttachmentRepository;
import com.school.repository.EmailNotificationRepository;
import com.school.security.CurrentUserService;
import com.school.service.SchoolContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Transactional outbox writer. {@link #enqueue} must run inside the caller's business transaction
 * (Propagation.MANDATORY): the email row commits atomically with the change that caused it (a fee payment, an
 * admission...), and disappears with it on rollback. Nothing is sent here; {@link EmailWorker} delivers later.
 */
@Service
public class EmailOutboxService {

    private static final Logger log = LoggerFactory.getLogger(EmailOutboxService.class);

    private final EmailNotificationRepository notificationRepository;
    private final EmailAttachmentRepository attachmentRepository;
    private final EmailTemplateService templateService;
    private final EmailSettingsService settingsService;
    private final SchoolContext schoolContext;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher events;
    private final AppProperties.Mail config;

    public EmailOutboxService(EmailNotificationRepository notificationRepository,
                              EmailAttachmentRepository attachmentRepository, EmailTemplateService templateService,
                              EmailSettingsService settingsService, SchoolContext schoolContext,
                              CurrentUserService currentUserService, ApplicationEventPublisher events,
                              AppProperties properties) {
        this.notificationRepository = notificationRepository;
        this.attachmentRepository = attachmentRepository;
        this.templateService = templateService;
        this.settingsService = settingsService;
        this.schoolContext = schoolContext;
        this.currentUserService = currentUserService;
        this.events = events;
        this.config = properties.getMail();
    }

    /**
     * @return the outbox row, or empty when skipped (no/invalid address, email disabled, template disabled, or the
     * event was already enqueued: deduplication by school + event id)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<EmailNotification> enqueue(EmailRequest request) {
        School school = schoolContext.currentSchool();
        return enqueue(school, request);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<EmailNotification> enqueue(School school, EmailRequest request) {
        Long schoolId = school.getId();
        String to = request.getToEmail() == null ? null : request.getToEmail().trim();
        if (!EmailSettingsService.isValidEmail(to)) {
            log.debug("Email {} skipped: no valid recipient address", request.getEventId());
            return Optional.empty();
        }
        EmailSettings settings = settingsService.forSchool(schoolId);
        if (!settings.isEnabled() && !request.getType().isMandatory()) {
            log.debug("Email {} skipped: email is disabled for school {}", request.getEventId(), schoolId);
            return Optional.empty();
        }
        EmailTemplateService.ResolvedTemplate template = templateService.resolve(schoolId, request.getType());
        if (!template.enabled()) {
            log.debug("Email {} skipped: template {} is disabled", request.getEventId(), request.getType());
            return Optional.empty();
        }
        String eventId = truncate(request.getEventId(), 150);
        if (notificationRepository.existsBySchoolIdAndEventId(schoolId, eventId)) {
            log.debug("Email {} skipped: duplicate event", eventId);
            return Optional.empty();
        }

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("schoolName", school.getName());
        vars.put("recipientName", StringUtils.hasText(request.getToName()) ? request.getToName() : "Parent/Guardian");
        vars.putAll(request.getVars());

        String body = EmailTemplateRenderer.render(template.htmlBody(), vars);
        String html = EmailTemplateRenderer.layout(school.getName(), addressOf(school), body);

        EmailNotification n = new EmailNotification();
        n.setSchoolId(schoolId);
        n.setEventId(eventId);
        n.setTemplateKey(request.getType());
        n.setRecipientEmail(to);
        n.setRecipientName(truncate(request.getToName(), 150));
        n.setSubject(EmailTemplateRenderer.renderSubject(template.subject(), vars));
        n.setHtmlBody(html);
        n.setTextBody(EmailTemplateRenderer.htmlToText(body));
        n.setStatus(EmailStatus.PENDING);
        n.setAttempts(0);
        n.setMaxAttempts(1 + Math.max(0, config.getMaxRetries()));
        n.setNextAttemptAt(LocalDateTime.now());
        n.setRelatedEntity(request.getRelatedEntity());
        n.setRelatedId(request.getRelatedId());
        n.setCreatedBy(currentUserService.currentUserReference());
        n = notificationRepository.save(n);

        for (EmailRequest.AttachmentSpec spec : request.getAttachments()) {
            EmailAttachment a = new EmailAttachment();
            a.setNotification(n);
            a.setFileName(truncate(spec.fileName(), 200));
            a.setContentType(spec.contentType());
            a.setSourceType(spec.sourceType());
            a.setSourceRef(spec.sourceRef());
            a.setContent(spec.content());
            attachmentRepository.save(a);
        }
        events.publishEvent(new EmailEnqueuedEvent(n.getId()));
        return Optional.of(n);
    }

    private static String addressOf(School s) {
        StringBuilder sb = new StringBuilder();
        for (String part : new String[]{s.getAddress(), s.getCity(), s.getState(), s.getPincode(), s.getPhone()}) {
            if (StringUtils.hasText(part)) {
                if (!sb.isEmpty()) {
                    sb.append(", ");
                }
                sb.append(part);
            }
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }
}
