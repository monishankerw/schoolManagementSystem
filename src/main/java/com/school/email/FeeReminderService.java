package com.school.email;

import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import com.school.tenancy.SchoolScope;
import com.school.tenancy.SchoolDirectory;
import com.school.dto.PendingFeeRow;
import com.school.entity.EmailSettings;
import com.school.service.AuditService;
import com.school.service.FeeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Pending-fee reminder emails: on demand from the Pending fees page, and weekly on a schedule. */
@Service
public class FeeReminderService {

    private static final Logger log = LoggerFactory.getLogger(FeeReminderService.class);

    private final FeeService feeService;
    private final EmailEvents emailEvents;
    private final EmailSettingsService settingsService;
    private final SchoolDirectory schools;
    private final TransactionTemplate tx;
    private final AuditService auditService;

    public FeeReminderService(FeeService feeService, EmailEvents emailEvents, EmailSettingsService settingsService,
                              SchoolDirectory schools, PlatformTransactionManager transactionManager,
                              AuditService auditService) {
        this.feeService = feeService;
        this.emailEvents = emailEvents;
        this.settingsService = settingsService;
        this.schools = schools;
        this.tx = new TransactionTemplate(transactionManager);
        this.auditService = auditService;
    }

    /** Queues one reminder per student with dues (and a parent email). Repeated runs on the same day are no-ops. */
    @Transactional
    public int sendReminders(Long classId) {
        int queued = 0;
        for (PendingFeeRow row : feeService.pendingFees(classId)) {
            if (emailEvents.feeReminder(row.getStudent(), feeService.duesForStudent(row.getStudent()))) {
                queued++;
            }
        }
        auditService.log("FEE_REMINDER", "EmailNotification", null, "Queued " + queued + " fee reminder email(s)"
                + (classId != null ? " for class " + classId : ""));
        return queued;
    }

    /** One transaction per school; a failure in one school does not stop the others. */
    @Scheduled(cron = "${app.mail.fee-reminder-cron:0 0 9 * * MON}", zone = "Asia/Kolkata")
    public void scheduledReminders() {
        for (SchoolDirectory.Info school : schools.activeSchools()) {
            try {
                SchoolScope.run(school.id(), () -> tx.executeWithoutResult(status -> remindSchool(school)));
            } catch (RuntimeException e) {
                log.error("Fee reminders of school {} failed", school.code(), e);
            }
        }
    }

    private void remindSchool(SchoolDirectory.Info school) {
        EmailSettings settings = settingsService.forSchool(school.id());
        if (!settings.isEnabled() || !settings.isFeeRemindersEnabled()) {
            return;
        }
        log.info("Scheduled fee reminders of {}: {} email(s) queued", school.code(), sendReminders(null));
    }
}
