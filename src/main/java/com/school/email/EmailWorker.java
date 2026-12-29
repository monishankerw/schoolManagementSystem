package com.school.email;

import com.school.tenancy.SchoolScope;
import com.school.config.AppProperties;
import com.school.entity.EmailAttachment;
import com.school.entity.EmailNotification;
import com.school.entity.EmailSettings;
import com.school.entity.enums.EmailStatus;
import com.school.repository.EmailAttachmentRepository;
import com.school.repository.EmailNotificationRepository;
import jakarta.annotation.PreDestroy;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.InetAddress;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Delivers outbox rows.
 * <ul>
 *   <li><b>Atomic claiming</b>: each due row is claimed with a conditional UPDATE, so several application instances
 *   can run the worker without sending an email twice. A crashed worker's claim expires after the lock time.</li>
 *   <li><b>Retries</b>: up to {@code app.mail.max-retries} (3) retries after the first attempt, with exponential
 *   backoff plus jitter (1, 2, 4 minutes by default). Permanent errors (invalid address) fail immediately.</li>
 *   <li><b>Rate limit</b>: at most {@code app.mail.rate-per-minute} emails per minute per instance, to stay within
 *   provider limits (Gmail, SES sandbox).</li>
 *   <li>Runs every {@code app.mail.worker-interval-ms} and right after a transaction that enqueued email commits.</li>
 * </ul>
 * Delivery is at-least-once: if the process dies after the SMTP server accepted a message but before SENT was
 * recorded, the message is sent again when the claim expires.
 */
@Component
public class EmailWorker {

    private static final Logger log = LoggerFactory.getLogger(EmailWorker.class);

    private final EmailNotificationRepository repository;
    private final EmailAttachmentRepository attachmentRepository;
    private final EmailSettingsService settingsService;
    private final EmailDeliveryService deliveryService;
    private final AppProperties.Mail config;
    private final TransactionTemplate tx;
    private final String workerId;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService wakeExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "email-worker-wake");
        t.setDaemon(true);
        return t;
    });
    private final Deque<Long> sentTimestamps = new ArrayDeque<>();

    public EmailWorker(EmailNotificationRepository repository, EmailAttachmentRepository attachmentRepository,
                       EmailSettingsService settingsService, EmailDeliveryService deliveryService,
                       AppProperties properties, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.attachmentRepository = attachmentRepository;
        this.settingsService = settingsService;
        this.deliveryService = deliveryService;
        this.config = properties.getMail();
        this.tx = new TransactionTemplate(transactionManager);
        this.workerId = hostName() + ":" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Scheduled(fixedDelayString = "${app.mail.worker-interval-ms:15000}", initialDelayString = "${app.mail.worker-initial-delay-ms:10000}")
    public void scheduledRun() {
        if (config.isWorkerEnabled()) {
            processDue();
        }
    }

    /** New email committed: deliver now instead of waiting for the next scheduled run (OTP, password reset). */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnqueued(EmailEnqueuedEvent event) {
        if (config.isWorkerEnabled()) {
            wakeExecutor.submit(this::processDue);
        }
    }

    /** Claims and delivers one batch. Safe to call concurrently (from several threads or instances). */
    public int processDue() {
        if (!running.compareAndSet(false, true)) {
            return 0;
        }
        int sent = 0;
        try {
            LocalDateTime now = LocalDateTime.now();
            List<Long> due = tx.execute(s -> repository.findDueIds(now, PageRequest.of(0, Math.max(1, config.getBatchSize()))));
            for (Long id : due) {
                if (!acquireRatePermit()) {
                    log.debug("Email rate limit of {}/min reached; remaining emails wait for the next run", config.getRatePerMinute());
                    break;
                }
                if (claim(id)) {
                    if (deliver(id)) {
                        sent++;
                    }
                }
            }
        } catch (RuntimeException e) {
            log.error("Email worker run failed", e);
        } finally {
            running.set(false);
        }
        return sent;
    }

    boolean claim(Long id) {
        LocalDateTime now = LocalDateTime.now();
        Integer updated = tx.execute(s -> repository.claim(id, workerId, now, now.plusMinutes(config.getLockMinutes())));
        return updated != null && updated == 1;
    }

    private boolean deliver(Long id) {
        EmailNotification n = tx.execute(s -> repository.findById(id).orElse(null));
        // The queue holds the emails of all schools; settings and attachments are read as the email's own school.
        return n != null && SchoolScope.call(n.getSchoolId(), () -> deliver(n));
    }

    private boolean deliver(EmailNotification n) {
        Long id = n.getId();
        try {
            EmailSettings settings = tx.execute(s -> settingsService.forSchool(n.getSchoolId()));
            List<EmailAttachment> attachments = tx.execute(s -> attachmentRepository.findByNotificationId(id));
            // No transaction while talking to the SMTP server: a slow provider must not hold a DB connection.
            // Generated PDF attachments open their own read-only transactions.
            String messageId;
            try {
                messageId = deliveryService.send(settings, n, attachments);
            } catch (Exception e) {
                throw new DeliveryException(e);
            }
            tx.executeWithoutResult(s -> repository.markSent(id, workerId, LocalDateTime.now(), truncate(messageId, 250)));
            log.info("Email {} ({}) sent to {}", id, n.getTemplateKey(), n.getRecipientEmail());
            return true;
        } catch (RuntimeException e) {
            Throwable cause = e instanceof DeliveryException ? e.getCause() : e;
            recordFailure(n, cause);
            return false;
        }
    }

    private void recordFailure(EmailNotification n, Throwable cause) {
        int attemptNo = n.getAttempts() + 1;
        boolean permanent = isPermanent(cause);
        boolean exhausted = attemptNo >= n.getMaxAttempts();
        EmailStatus status = permanent || exhausted ? EmailStatus.FAILED : EmailStatus.PENDING;
        LocalDateTime next = LocalDateTime.now().plus(backoff(attemptNo));
        String error = truncate(cause.getClass().getSimpleName() + ": " + String.valueOf(cause.getMessage()), 1000);
        tx.executeWithoutResult(s -> repository.markFailed(n.getId(), workerId, status, next, error));
        if (status == EmailStatus.FAILED) {
            log.warn("Email {} to {} FAILED after {} attempt(s){}: {}", n.getId(), n.getRecipientEmail(), attemptNo,
                    permanent ? " (permanent error)" : "", error);
        } else {
            log.info("Email {} attempt {} failed, retrying at {}: {}", n.getId(), attemptNo, next, error);
        }
    }

    /** base x 2^(attempt-1), +/-20% jitter so many failed emails do not retry in lock-step. */
    Duration backoff(int attemptNo) {
        long base = Math.max(1, config.getBackoffBaseSeconds());
        long seconds = base * (1L << Math.min(attemptNo - 1, 10));
        double jitter = 0.8 + ThreadLocalRandom.current().nextDouble() * 0.4;
        return Duration.ofMillis((long) (seconds * 1000 * jitter));
    }

    static boolean isPermanent(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof BrevoApiClient.BrevoApiException api) {
                return api.isPermanent();
            }
            if (c instanceof AddressException) {
                return true;
            }
            if (c instanceof SendFailedException sfe && sfe.getInvalidAddresses() != null
                    && sfe.getInvalidAddresses().length > 0) {
                return true;
            }
        }
        return false;
    }

    private synchronized boolean acquireRatePermit() {
        long now = System.currentTimeMillis();
        while (!sentTimestamps.isEmpty() && sentTimestamps.peekFirst() <= now - 60_000) {
            sentTimestamps.pollFirst();
        }
        if (sentTimestamps.size() >= Math.max(1, config.getRatePerMinute())) {
            return false;
        }
        sentTimestamps.addLast(now);
        return true;
    }

    public String getWorkerId() {
        return workerId;
    }

    @PreDestroy
    void shutdown() {
        wakeExecutor.shutdownNow();
    }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "worker";
        }
    }

    /** Wraps checked mail exceptions so they leave the transaction callback. */
    static class DeliveryException extends RuntimeException {
        DeliveryException(Throwable cause) {
            super(cause);
        }
    }
}
