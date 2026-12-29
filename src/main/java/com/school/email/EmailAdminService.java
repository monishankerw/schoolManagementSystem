package com.school.email;

import com.school.entity.EmailAttachment;
import com.school.entity.EmailNotification;
import com.school.entity.EmailSettings;
import com.school.entity.School;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.EmailAttachmentRepository;
import com.school.repository.EmailNotificationRepository;
import com.school.security.CurrentUserService;
import com.school.security.RateLimiter;
import com.school.service.AuditService;
import com.school.service.SchoolContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Email administration: dashboard counts, history, retry/cancel, test email and simple messages. Every lookup is
 * scoped to the current school, so an id from another school is "not found" (data isolation).
 */
@Service
public class EmailAdminService {

    private final EmailNotificationRepository repository;
    private final EmailAttachmentRepository attachmentRepository;
    private final EmailOutboxService outbox;
    private final EmailDeliveryService deliveryService;
    private final EmailSettingsService settingsService;
    private final MailSenderFactory senderFactory;
    private final SchoolContext schoolContext;
    private final CurrentUserService currentUserService;
    private final RateLimiter rateLimiter;
    private final AuditService auditService;
    private final TransactionTemplate tx;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;

    public EmailAdminService(EmailNotificationRepository repository, EmailAttachmentRepository attachmentRepository,
                             EmailOutboxService outbox, EmailDeliveryService deliveryService,
                             EmailSettingsService settingsService, MailSenderFactory senderFactory,
                             SchoolContext schoolContext, CurrentUserService currentUserService, RateLimiter rateLimiter,
                             AuditService auditService, PlatformTransactionManager transactionManager,
                             org.springframework.context.ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.attachmentRepository = attachmentRepository;
        this.outbox = outbox;
        this.deliveryService = deliveryService;
        this.settingsService = settingsService;
        this.senderFactory = senderFactory;
        this.schoolContext = schoolContext;
        this.currentUserService = currentUserService;
        this.rateLimiter = rateLimiter;
        this.auditService = auditService;
        this.tx = new TransactionTemplate(transactionManager);
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Map<EmailStatus, Long> counts() {
        Map<EmailStatus, Long> counts = new EnumMap<>(EmailStatus.class);
        for (EmailStatus s : EmailStatus.values()) {
            counts.put(s, 0L);
        }
        for (Object[] row : repository.countByStatus(schoolContext.currentSchoolId())) {
            counts.put((EmailStatus) row[0], (Long) row[1]);
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public Page<EmailNotification> search(EmailStatus status, EmailTemplateType template, String q, Pageable pageable) {
        return repository.search(schoolContext.currentSchoolId(), status, template, q, pageable);
    }

    @Transactional(readOnly = true)
    public EmailNotification get(Long id) {
        return repository.findByIdAndSchoolId(id, schoolContext.currentSchoolId())
                .orElseThrow(() -> new ResourceNotFoundException("Email", id));
    }

    @Transactional(readOnly = true)
    public List<EmailAttachment> attachments(Long id) {
        get(id);
        return attachmentRepository.findByNotificationId(id);
    }

    /** FAILED (or CANCELLED) email goes back to the queue with a fresh retry budget. */
    @Transactional
    public EmailNotification retry(Long id) {
        EmailNotification n = get(id);
        if (n.getStatus() != EmailStatus.FAILED && n.getStatus() != EmailStatus.CANCELLED) {
            throw new BusinessException("Only failed or cancelled emails can be retried (this one is " + n.getStatus() + ").");
        }
        n.setStatus(EmailStatus.PENDING);
        n.setAttempts(0);
        n.setNextAttemptAt(LocalDateTime.now());
        n.setLockedBy(null);
        n.setLockedUntil(null);
        auditService.log("EMAIL_RETRY", "EmailNotification", id, "Retry requested for email to " + n.getRecipientEmail());
        eventPublisher.publishEvent(new EmailEnqueuedEvent(n.getId()));   // worker runs right after commit
        return n;
    }

    @Transactional
    public int retryAllFailed() {
        int n = repository.retryAllFailed(schoolContext.currentSchoolId(), LocalDateTime.now());
        eventPublisher.publishEvent(new EmailEnqueuedEvent(null));
        auditService.log("EMAIL_RETRY", "EmailNotification", null, "Retry requested for " + n + " failed email(s)");
        return n;
    }

    @Transactional
    public EmailNotification cancel(Long id) {
        EmailNotification n = get(id);
        if (n.getStatus() != EmailStatus.PENDING) {
            throw new BusinessException("Only pending emails can be cancelled.");
        }
        n.setStatus(EmailStatus.CANCELLED);
        auditService.log("EMAIL_CANCEL", "EmailNotification", id, "Cancelled email to " + n.getRecipientEmail());
        return n;
    }

    /** Simple text email through the outbox (not sent immediately). */
    @Transactional
    public EmailNotification sendSimple(String to, String subject, String message) {
        if (!EmailSettingsService.isValidEmail(to)) {
            throw new BusinessException("Enter a valid recipient email address.");
        }
        if (!StringUtils.hasText(subject) || !StringUtils.hasText(message)) {
            throw new BusinessException("Subject and message are required.");
        }
        rateLimiter.check("email:simple:" + currentUserService.username(), 20, Duration.ofMinutes(10),
                "Too many emails sent from this account. Please wait a few minutes.");
        return outbox.enqueue(EmailRequest.of("GENERAL:" + UUID.randomUUID(), EmailTemplateType.GENERAL, to.trim(), null)
                        .var("subject", subject.trim()).var("messageHtml", EmailTemplateRenderer.paragraphs(message)))
                .orElseThrow(() -> new BusinessException("The email could not be queued."));
    }

    /**
     * Sends a test email right now (bypassing the queue) so the owner sees the provider's answer, and records
     * it in the history as SENT or FAILED.
     */
    public TestResult sendTest(String to) {
        if (!EmailSettingsService.isValidEmail(to)) {
            throw new BusinessException("Enter a valid email address for the test.");
        }
        rateLimiter.check("email:test:" + currentUserService.username(), 5, Duration.ofMinutes(5),
                "Too many test emails. Please wait a few minutes.");
        EmailSettings settings = settingsService.current();
        School school = schoolContext.currentSchool();
        EmailNotification n = tx.execute(s -> outbox.enqueue(school, EmailRequest.of("TEST:" + UUID.randomUUID(),
                        EmailTemplateType.TEST_EMAIL, to.trim(), null).var("provider", settings.getProvider().getLabel()))
                .orElseThrow(() -> new BusinessException("The test email could not be created.")));
        // Mark it as being handled here so the background worker does not pick it up as well.
        tx.executeWithoutResult(s -> {
            EmailNotification row = repository.findById(n.getId()).orElseThrow();
            row.setStatus(EmailStatus.PROCESSING);
            row.setLockedBy("test-email");
            row.setLockedUntil(LocalDateTime.now().plusMinutes(5));
        });
        try {
            String messageId = deliveryService.send(settings, n, List.of());
            tx.executeWithoutResult(s -> repository.markSent(n.getId(), "test-email", LocalDateTime.now(), messageId));
            auditService.log("EMAIL_TEST", "EmailNotification", n.getId(), "Test email sent to " + to + " via " + settings.getProvider());
            return new TestResult(true, "Test email sent to " + to + " via " + settings.getProvider().getLabel() + ".", n.getId());
        } catch (Exception e) {
            String error = e.getClass().getSimpleName() + ": " + e.getMessage();
            tx.executeWithoutResult(s -> repository.markFailed(n.getId(), "test-email", EmailStatus.FAILED,
                    LocalDateTime.now(), error.length() > 1000 ? error.substring(0, 1000) : error));
            auditService.log("EMAIL_TEST", "EmailNotification", n.getId(), "Test email failed: " + error);
            return new TestResult(false, "Test email failed: " + error, n.getId());
        }
    }

    public List<MailSenderFactory.ProviderStatus> providerStatuses() {
        return senderFactory.statuses();
    }

    public record TestResult(boolean success, String message, Long notificationId) {
    }

}
