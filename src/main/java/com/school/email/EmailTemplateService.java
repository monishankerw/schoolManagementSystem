package com.school.email;

import com.school.entity.EmailTemplate;
import com.school.entity.enums.EmailTemplateType;
import com.school.exception.BusinessException;
import com.school.repository.EmailTemplateRepository;
import com.school.security.CurrentUserService;
import com.school.service.AuditService;
import com.school.service.SchoolContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Built-in templates with optional per-school overrides (subject, HTML body, enabled flag). */
@Service
public class EmailTemplateService {

    private final EmailTemplateRepository repository;
    private final SchoolContext schoolContext;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public EmailTemplateService(EmailTemplateRepository repository, SchoolContext schoolContext,
                                CurrentUserService currentUserService, AuditService auditService) {
        this.repository = repository;
        this.schoolContext = schoolContext;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    /** Effective template (override or built-in) as rendered by the outbox. */
    public record ResolvedTemplate(EmailTemplateType type, String subject, String htmlBody, boolean enabled,
                                   boolean customised) {
    }

    @Transactional(readOnly = true)
    public ResolvedTemplate resolve(Long schoolId, EmailTemplateType type) {
        return repository.findBySchoolIdAndTemplateKey(schoolId, type)
                .map(t -> new ResolvedTemplate(type, t.getSubject(), t.getHtmlBody(), t.isEnabled() || type.isMandatory(), true))
                .orElse(new ResolvedTemplate(type, type.getDefaultSubject(), type.getDefaultHtml(), true, false));
    }

    @Transactional(readOnly = true)
    public List<ResolvedTemplate> listForCurrentSchool() {
        Long schoolId = schoolContext.currentSchoolId();
        Map<EmailTemplateType, EmailTemplate> overrides = repository.findBySchoolId(schoolId).stream()
                .collect(Collectors.toMap(EmailTemplate::getTemplateKey, Function.identity()));
        return Arrays.stream(EmailTemplateType.values()).map(type -> {
            EmailTemplate t = overrides.get(type);
            return t == null ? new ResolvedTemplate(type, type.getDefaultSubject(), type.getDefaultHtml(), true, false)
                    : new ResolvedTemplate(type, t.getSubject(), t.getHtmlBody(), t.isEnabled() || type.isMandatory(), true);
        }).toList();
    }

    @Transactional
    public ResolvedTemplate save(EmailTemplateType type, String subject, String htmlBody, boolean enabled) {
        if (!StringUtils.hasText(subject) || subject.length() > 200) {
            throw new BusinessException("Subject is required (max 200 characters).");
        }
        if (!StringUtils.hasText(htmlBody) || htmlBody.length() > 100_000) {
            throw new BusinessException("Body is required (max 100,000 characters).");
        }
        if (!enabled && type.isMandatory()) {
            throw new BusinessException(type.getLabel() + " emails cannot be disabled.");
        }
        Long schoolId = schoolContext.currentSchoolId();
        EmailTemplate t = repository.findBySchoolIdAndTemplateKey(schoolId, type).orElseGet(() -> {
            EmailTemplate n = new EmailTemplate();
            n.setSchoolId(schoolId);
            n.setTemplateKey(type);
            return n;
        });
        t.setSubject(subject.trim());
        t.setHtmlBody(htmlBody);
        t.setEnabled(enabled);
        t.setUpdatedBy(currentUserService.currentUserReference());
        repository.save(t);
        auditService.log("UPDATE", "EmailTemplate", t.getId(), type + " template updated (enabled=" + enabled + ")");
        return new ResolvedTemplate(type, t.getSubject(), t.getHtmlBody(), enabled, true);
    }

    @Transactional
    public void resetToDefault(EmailTemplateType type) {
        Long schoolId = schoolContext.currentSchoolId();
        repository.findBySchoolIdAndTemplateKey(schoolId, type).ifPresent(t -> {
            repository.delete(t);
            auditService.log("RESET", "EmailTemplate", t.getId(), type + " template reset to default");
        });
    }

    /** Sample values so previews look like real emails. */
    public static Map<String, String> sampleVariables(EmailTemplateType type, String schoolName) {
        Map<String, String> v = new java.util.LinkedHashMap<>();
        v.put("schoolName", schoolName);
        v.put("recipientName", "Mr. Ramesh Kumar");
        v.put("studentName", "Rahul Kumar");
        v.put("admissionNo", "ADM202600001");
        v.put("className", "Class 8 - A");
        v.put("admissionDate", "02-04-2026");
        v.put("date", "20-12-2026");
        v.put("receiptNo", "RCP-20261220-000123");
        v.put("amount", "15,000.00");
        v.put("feeType", "TUITION");
        v.put("paymentDate", "20-12-2026");
        v.put("paymentMode", "UPI");
        v.put("balance", "12,500.00");
        v.put("examName", "Annual Examination");
        v.put("startDate", "02-03-2027");
        v.put("endDate", "14-03-2027");
        v.put("percentage", "86.40");
        v.put("grade", "A2");
        v.put("rank", "3");
        v.put("result", "PASS");
        v.put("username", "ramesh.k");
        v.put("expiresInMinutes", "30");
        v.put("otp", "482913");
        v.put("month", "2026-11");
        v.put("netAmount", "66,500.00");
        v.put("title", "Winter vacation schedule");
        v.put("publishDate", "20-12-2026");
        v.put("subject", "Message from the office");
        v.put("provider", "Gmail SMTP");
        v.put("detailsTable", EmailTemplateRenderer.detailsTable(Map.of("Student", "Rahul Kumar", "Class", "Class 8 - A")));
        v.put("duesTable", EmailTemplateRenderer.detailsTable(Map.of("TUITION (due 30-04-2026)", "Rs. 12,500.00")));
        v.put("portalButton", EmailTemplateRenderer.button("Open parent portal", "https://school.example.com/portal"));
        v.put("resetButton", EmailTemplateRenderer.button("Reset password", "https://school.example.com/reset-password?token=sample"));
        v.put("contentHtml", EmailTemplateRenderer.paragraphs("The school will remain closed from 25 December to 5 January."));
        v.put("messageHtml", EmailTemplateRenderer.paragraphs("Dear parent,\nThis is a sample message."));
        return v;
    }
}
