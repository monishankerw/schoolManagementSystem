package com.school.api;

import com.school.dto.EmailNotificationResponse;
import com.school.email.EmailAdminService;
import com.school.email.EmailSettingsService;
import com.school.email.EmailTemplateService;
import com.school.email.FeeReminderService;
import com.school.entity.EmailSettings;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;
import com.school.entity.enums.MailProvider;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Email administration API (owners only).
 * <pre>
 * GET  /api/email/stats                      pending/processing/sent/failed/cancelled counts
 * GET  /api/email/notifications?status=&template=&q=&page=&size=
 * GET  /api/email/notifications/{id}
 * POST /api/email/notifications/{id}/retry   failed -> pending (fresh retry budget)
 * POST /api/email/notifications/{id}/cancel  pending -> cancelled
 * POST /api/email/retry-failed
 * POST /api/email/send                       {"to","subject","message"} simple text email (queued)
 * POST /api/email/test                       {"to"} sends immediately and reports the provider's answer
 * GET  /api/email/settings | PUT /api/email/settings
 * GET  /api/email/templates | PUT /api/email/templates/{key} | DELETE /api/email/templates/{key} (reset)
 * POST /api/email/fee-reminders?classId=     queue pending-fee reminders (OWNER, ACCOUNTANT)
 * </pre>
 */
@RestController
@RequestMapping("/api/email")
@PreAuthorize("hasRole('OWNER')")
public class EmailApiController {

    private static final Set<String> SORTABLE = Set.of("createdAt", "status", "recipientEmail", "sentAt");

    private final EmailAdminService adminService;
    private final EmailSettingsService settingsService;
    private final EmailTemplateService templateService;
    private final FeeReminderService feeReminderService;

    public EmailApiController(EmailAdminService adminService, EmailSettingsService settingsService,
                              EmailTemplateService templateService, FeeReminderService feeReminderService) {
        this.adminService = adminService;
        this.settingsService = settingsService;
        this.templateService = templateService;
        this.feeReminderService = feeReminderService;
    }

    @GetMapping("/stats")
    public Map<EmailStatus, Long> stats() {
        return adminService.counts();
    }

    @GetMapping("/notifications")
    public Page<EmailNotificationResponse> list(@RequestParam(required = false) EmailStatus status,
                                                @RequestParam(required = false) EmailTemplateType template,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size,
                                                @RequestParam(required = false) String sort) {
        return adminService.search(status, template, PageUtils.normalize(q),
                PageUtils.pageable(page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(EmailNotificationResponse::of);
    }

    @GetMapping("/notifications/{id}")
    public EmailNotificationResponse get(@PathVariable Long id) {
        return EmailNotificationResponse.of(adminService.get(id));
    }

    @PostMapping("/notifications/{id}/retry")
    public EmailNotificationResponse retry(@PathVariable Long id) {
        return EmailNotificationResponse.of(adminService.retry(id));
    }

    @PostMapping("/notifications/{id}/cancel")
    public EmailNotificationResponse cancel(@PathVariable Long id) {
        return EmailNotificationResponse.of(adminService.cancel(id));
    }

    @PostMapping("/retry-failed")
    public Map<String, Integer> retryFailed() {
        return Map.of("requeued", adminService.retryAllFailed());
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EmailNotificationResponse send(@Valid @RequestBody SimpleEmailRequest request) {
        return EmailNotificationResponse.of(adminService.sendSimple(request.to(), request.subject(), request.message()));
    }

    @PostMapping("/test")
    public EmailAdminService.TestResult test(@Valid @RequestBody TestEmailRequest request) {
        return adminService.sendTest(request.to());
    }

    @GetMapping("/settings")
    public Map<String, Object> settings() {
        EmailSettings s = settingsService.current();
        return Map.of("provider", s.getProvider(), "fromEmail", nullToEmpty(s.getFromEmail()),
                "fromName", nullToEmpty(s.getFromName()), "replyTo", nullToEmpty(s.getReplyTo()),
                "enabled", s.isEnabled(), "feeRemindersEnabled", s.isFeeRemindersEnabled(),
                "providers", adminService.providerStatuses());
    }

    @PutMapping("/settings")
    public Map<String, Object> updateSettings(@Valid @RequestBody SettingsRequest r) {
        settingsService.update(r.provider(), r.fromEmail(), r.fromName(), r.replyTo(), r.enabled(), r.feeRemindersEnabled());
        return settings();
    }

    @GetMapping("/templates")
    public List<EmailTemplateService.ResolvedTemplate> templates() {
        return templateService.listForCurrentSchool();
    }

    @PutMapping("/templates/{key}")
    public EmailTemplateService.ResolvedTemplate updateTemplate(@PathVariable EmailTemplateType key,
                                                                @Valid @RequestBody TemplateRequest r) {
        return templateService.save(key, r.subject(), r.htmlBody(), r.enabled() == null || r.enabled());
    }

    @DeleteMapping("/templates/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetTemplate(@PathVariable EmailTemplateType key) {
        templateService.resetToDefault(key);
    }

    @PostMapping("/fee-reminders")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    public Map<String, Integer> feeReminders(@RequestParam(required = false) Long classId) {
        return Map.of("queued", feeReminderService.sendReminders(classId));
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    public record SimpleEmailRequest(@NotBlank @Email @Size(max = 150) String to,
                                     @NotBlank @Size(max = 200) String subject,
                                     @NotBlank @Size(max = 10000) String message) {
    }

    public record TestEmailRequest(@NotBlank @Email @Size(max = 150) String to) {
    }

    public record SettingsRequest(@NotNull MailProvider provider, @Email @Size(max = 150) String fromEmail,
                                  @Size(max = 150) String fromName, @Email @Size(max = 150) String replyTo,
                                  boolean enabled, boolean feeRemindersEnabled) {
    }

    public record TemplateRequest(@NotBlank @Size(max = 200) String subject, @NotBlank @Size(max = 100000) String htmlBody,
                                  Boolean enabled) {
    }
}
