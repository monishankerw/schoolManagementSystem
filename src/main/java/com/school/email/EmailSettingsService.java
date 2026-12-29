package com.school.email;

import com.school.config.AppProperties;
import com.school.entity.EmailSettings;
import com.school.entity.enums.MailProvider;
import com.school.exception.BusinessException;
import com.school.repository.EmailSettingsRepository;
import com.school.service.AuditService;
import com.school.service.SchoolContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/** Per-school email settings (provider, sender identity, master switch). */
@Service
public class EmailSettingsService {

    static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final EmailSettingsRepository repository;
    private final SchoolContext schoolContext;
    private final AppProperties.Mail config;
    private final AuditService auditService;

    public EmailSettingsService(EmailSettingsRepository repository, SchoolContext schoolContext, AppProperties properties,
                                AuditService auditService) {
        this.repository = repository;
        this.schoolContext = schoolContext;
        this.config = properties.getMail();
        this.auditService = auditService;
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 150 && EMAIL.matcher(email.trim()).matches();
    }

    /** Settings of a school; if none were saved yet, an unsaved default from the environment. */
    @Transactional(readOnly = true)
    public EmailSettings forSchool(Long schoolId) {
        return repository.findBySchoolId(schoolId).orElseGet(() -> defaults(schoolId));
    }

    @Transactional(readOnly = true)
    public EmailSettings current() {
        return forSchool(schoolContext.currentSchoolId());
    }

    @Transactional
    public EmailSettings update(MailProvider provider, String fromEmail, String fromName, String replyTo,
                                boolean enabled, boolean feeRemindersEnabled) {
        if (provider == null) {
            throw new BusinessException("Choose an email provider.");
        }
        if (StringUtils.hasText(fromEmail) && !isValidEmail(fromEmail)) {
            throw new BusinessException("Enter a valid sender email address.");
        }
        if (StringUtils.hasText(replyTo) && !isValidEmail(replyTo)) {
            throw new BusinessException("Enter a valid reply-to email address.");
        }
        Long schoolId = schoolContext.currentSchoolId();
        EmailSettings s = repository.findBySchoolId(schoolId).orElseGet(() -> defaults(schoolId));
        s.setProvider(provider);
        s.setFromEmail(trim(fromEmail));
        s.setFromName(trim(fromName));
        s.setReplyTo(trim(replyTo));
        s.setEnabled(enabled);
        s.setFeeRemindersEnabled(feeRemindersEnabled);
        EmailSettings saved = repository.save(s);
        auditService.log("UPDATE", "EmailSettings", saved.getId(), "Provider " + provider + ", enabled=" + enabled);
        return saved;
    }

    private EmailSettings defaults(Long schoolId) {
        EmailSettings s = new EmailSettings();
        s.setSchoolId(schoolId);
        MailProvider p;
        try {
            p = MailProvider.valueOf(config.getDefaultProvider().trim().toUpperCase());
        } catch (RuntimeException e) {
            p = MailProvider.LOG;
        }
        s.setProvider(p);
        s.setFromEmail(trim(config.getDefaultFromEmail()));
        s.setFromName(trim(config.getDefaultFromName()));
        s.setEnabled(true);
        s.setFeeRemindersEnabled(true);
        return s;
    }

    private static String trim(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }
}
