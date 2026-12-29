package com.school.controller;

import com.school.email.EmailAdminService;
import com.school.email.EmailSettingsService;
import com.school.email.EmailTemplateRenderer;
import com.school.email.EmailTemplateService;
import com.school.entity.EmailNotification;
import com.school.entity.EmailSettings;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;
import com.school.entity.enums.MailProvider;
import com.school.service.SchoolContext;
import com.school.utility.PageUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Email dashboard/history, settings with test email, and template management (owners). */
@Controller
@RequestMapping("/email")
@PreAuthorize("hasRole('OWNER')")
public class EmailController {

    private static final Set<String> SORTABLE = Set.of("createdAt", "status", "recipientEmail", "sentAt");

    private final EmailAdminService adminService;
    private final EmailSettingsService settingsService;
    private final EmailTemplateService templateService;
    private final SchoolContext schoolContext;

    public EmailController(EmailAdminService adminService, EmailSettingsService settingsService,
                           EmailTemplateService templateService, SchoolContext schoolContext) {
        this.adminService = adminService;
        this.settingsService = settingsService;
        this.templateService = templateService;
        this.schoolContext = schoolContext;
    }

    // ---------- Dashboard & history ----------

    @GetMapping
    public String dashboard(@RequestParam(required = false) EmailStatus status,
                            @RequestParam(required = false) EmailTemplateType template,
                            @RequestParam(required = false) String q,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size,
                            @RequestParam(required = false) String sort, Model model) {
        Page<EmailNotification> emails = adminService.search(status, template, PageUtils.normalize(q),
                PageUtils.pageable(page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("status", status);
        filters.put("template", template);
        filters.put("q", q);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("emails", emails);
        model.addAttribute("counts", adminService.counts());
        model.addAttribute("status", status);
        model.addAttribute("template", template);
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        model.addAttribute("statuses", EmailStatus.values());
        model.addAttribute("templates", EmailTemplateType.values());
        model.addAttribute("settings", settingsService.current());
        return "email/dashboard";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("email", adminService.get(id));
        model.addAttribute("attachments", adminService.attachments(id));
        return "email/detail";
    }

    @PostMapping("/{id}/retry")
    public String retry(@PathVariable Long id, RedirectAttributes redirect) {
        adminService.retry(id);
        redirect.addFlashAttribute("successMessage", "Email queued again.");
        return "redirect:/email/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        adminService.cancel(id);
        redirect.addFlashAttribute("successMessage", "Email cancelled.");
        return "redirect:/email/" + id;
    }

    @PostMapping("/retry-failed")
    public String retryFailed(RedirectAttributes redirect) {
        int n = adminService.retryAllFailed();
        redirect.addFlashAttribute("successMessage", n + " failed email(s) queued again.");
        return "redirect:/email?status=PENDING";
    }

    @PostMapping("/send")
    public String send(@RequestParam String to, @RequestParam String subject, @RequestParam String message,
                       RedirectAttributes redirect) {
        EmailNotification n = adminService.sendSimple(to, subject, message);
        redirect.addFlashAttribute("successMessage", "Email to " + n.getRecipientEmail() + " queued.");
        return "redirect:/email";
    }

    // ---------- Settings ----------

    @GetMapping("/settings")
    public String settings(Model model) {
        model.addAttribute("settings", settingsService.current());
        model.addAttribute("providers", MailProvider.values());
        model.addAttribute("statuses", adminService.providerStatuses());
        return "email/settings";
    }

    @PostMapping("/settings")
    public String saveSettings(@RequestParam MailProvider provider, @RequestParam(required = false) String fromEmail,
                               @RequestParam(required = false) String fromName, @RequestParam(required = false) String replyTo,
                               @RequestParam(defaultValue = "false") boolean enabled,
                               @RequestParam(defaultValue = "false") boolean feeRemindersEnabled,
                               RedirectAttributes redirect) {
        settingsService.update(provider, fromEmail, fromName, replyTo, enabled, feeRemindersEnabled);
        redirect.addFlashAttribute("successMessage", "Email settings saved.");
        return "redirect:/email/settings";
    }

    @PostMapping("/settings/test")
    public String test(@RequestParam String to, RedirectAttributes redirect) {
        EmailAdminService.TestResult result = adminService.sendTest(to);
        redirect.addFlashAttribute(result.success() ? "successMessage" : "errorMessage", result.message());
        return "redirect:/email/settings";
    }

    // ---------- Templates ----------

    @GetMapping("/templates")
    public String templates(Model model) {
        model.addAttribute("templates", templateService.listForCurrentSchool());
        return "email/templates";
    }

    @GetMapping("/templates/{key}")
    public String editTemplate(@PathVariable EmailTemplateType key, Model model) {
        EmailTemplateService.ResolvedTemplate t = templateService.resolve(schoolContext.currentSchoolId(), key);
        return templateView(model, key, t.subject(), t.htmlBody(), t.enabled(), t.customised());
    }

    @PostMapping("/templates/{key}")
    public String saveTemplate(@PathVariable EmailTemplateType key, @RequestParam String subject,
                               @RequestParam String htmlBody, @RequestParam(defaultValue = "false") boolean enabled,
                               RedirectAttributes redirect) {
        templateService.save(key, subject, htmlBody, enabled);
        redirect.addFlashAttribute("successMessage", key.getLabel() + " template saved.");
        return "redirect:/email/templates/" + key;
    }

    @PostMapping("/templates/{key}/preview")
    public String previewTemplate(@PathVariable EmailTemplateType key, @RequestParam String subject,
                                  @RequestParam String htmlBody, @RequestParam(defaultValue = "false") boolean enabled,
                                  Model model) {
        EmailTemplateService.ResolvedTemplate saved = templateService.resolve(schoolContext.currentSchoolId(), key);
        return templateView(model, key, subject, htmlBody, enabled, saved.customised());
    }

    @PostMapping("/templates/{key}/reset")
    public String resetTemplate(@PathVariable EmailTemplateType key, RedirectAttributes redirect) {
        templateService.resetToDefault(key);
        redirect.addFlashAttribute("successMessage", key.getLabel() + " template reset to the built-in version.");
        return "redirect:/email/templates/" + key;
    }

    private String templateView(Model model, EmailTemplateType key, String subject, String htmlBody, boolean enabled,
                                boolean customised) {
        String schoolName = schoolContext.currentSchool().getName();
        Map<String, String> sample = EmailTemplateService.sampleVariables(key, schoolName);
        model.addAttribute("type", key);
        model.addAttribute("subject", subject);
        model.addAttribute("htmlBody", htmlBody);
        model.addAttribute("enabled", enabled);
        model.addAttribute("customised", customised);
        model.addAttribute("previewSubject", EmailTemplateRenderer.renderSubject(subject, sample));
        model.addAttribute("previewHtml", EmailTemplateRenderer.layout(schoolName, null,
                EmailTemplateRenderer.render(htmlBody, sample)));
        return "email/template-form";
    }
}
