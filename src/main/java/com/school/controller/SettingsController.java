package com.school.controller;

import com.school.entity.enums.InstitutionType;
import com.school.dto.AcademicYearForm;
import com.school.dto.SchoolForm;
import com.school.entity.AcademicYear;
import com.school.service.AcademicYearService;
import com.school.entity.enums.ImageSlot;
import com.school.service.AuditService;
import com.school.service.BrandingService;
import com.school.service.MediaService;
import org.springframework.web.multipart.MultipartFile;
import com.school.service.SchoolService;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.Set;

/** School profile, academic years and the audit trail (owners only). */
@Controller
@PreAuthorize("hasRole('OWNER')")
public class SettingsController {

    private final SchoolService schoolService;
    private final AcademicYearService academicYearService;
    private final AuditService auditService;
    private final MediaService mediaService;
    private final BrandingService brandingService;

    public SettingsController(SchoolService schoolService, AcademicYearService academicYearService, AuditService auditService,
                              MediaService mediaService, BrandingService brandingService) {
        this.schoolService = schoolService;
        this.academicYearService = academicYearService;
        this.auditService = auditService;
        this.mediaService = mediaService;
        this.brandingService = brandingService;
    }

    // ---------- Branding & images ----------

    @GetMapping("/settings/branding")
    public String branding(Model model) {
        java.util.Map<ImageSlot, java.util.List<com.school.entity.MediaFile>> bySlot = new java.util.LinkedHashMap<>();
        for (ImageSlot slot : ImageSlot.values()) {
            if (slot.isBranding()) {
                bySlot.put(slot, new java.util.ArrayList<>());
            }
        }
        mediaService.brandingImages(null).forEach(m -> bySlot.get(m.getSlot()).add(m));
        model.addAttribute("imagesBySlot", bySlot);
        if (!model.containsAttribute("themeForm")) {
            model.addAttribute("themeForm", brandingService.theme());
        }
        return "settings/branding";
    }

    @PostMapping("/settings/branding/theme")
    public String saveTheme(@Valid @ModelAttribute("themeForm") com.school.dto.ThemeForm form, BindingResult result,
                            Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return branding(model);
        }
        brandingService.updateTheme(form);
        redirect.addFlashAttribute("successMessage", "Colours and footer saved.");
        return "redirect:/settings/branding";
    }

    @PostMapping("/settings/branding/upload")
    public String uploadImage(@RequestParam ImageSlot slot, @RequestParam("file") MultipartFile file,
                              @RequestParam(required = false) String altText, RedirectAttributes redirect)
            throws java.io.IOException {
        mediaService.upload(slot, file.getBytes(), file.getOriginalFilename(), altText);
        redirect.addFlashAttribute("successMessage", "Image uploaded: " + slot.getDescription() + ".");
        return "redirect:/settings/branding#" + slot.name();
    }

    @PostMapping("/settings/branding/{id}/active")
    public String setActive(@PathVariable Long id, @RequestParam boolean active, RedirectAttributes redirect) {
        com.school.entity.MediaFile m = mediaService.update(id, active, null, null);
        redirect.addFlashAttribute("successMessage", active ? "Image is now in use." : "Image hidden.");
        return "redirect:/settings/branding#" + m.getSlot().name();
    }

    @PostMapping("/settings/branding/{id}/order")
    public String setOrder(@PathVariable Long id, @RequestParam int sortOrder, RedirectAttributes redirect) {
        com.school.entity.MediaFile m = mediaService.update(id, null, sortOrder, null);
        redirect.addFlashAttribute("successMessage", "Display order saved.");
        return "redirect:/settings/branding#" + m.getSlot().name();
    }

    @PostMapping("/settings/branding/{id}/delete")
    public String deleteImage(@PathVariable Long id, RedirectAttributes redirect) {
        mediaService.delete(id);
        redirect.addFlashAttribute("successMessage", "Image deleted.");
        return "redirect:/settings/branding";
    }

    @PostMapping("/settings/branding/rotation")
    public String rotation(@RequestParam int seconds, RedirectAttributes redirect) {
        brandingService.updateRotationSeconds(seconds);
        redirect.addFlashAttribute("successMessage", seconds == 0 ? "Automatic background change turned off."
                : "Backgrounds now change every " + seconds + " seconds.");
        return "redirect:/settings/branding";
    }

    @GetMapping("/settings")
    public String settings(Model model) {
        if (!model.containsAttribute("schoolForm")) {
            model.addAttribute("schoolForm", SchoolForm.of(schoolService.getSchool()));
        }
        model.addAttribute("types", InstitutionType.values());
        model.addAttribute("years", academicYearService.findAll());
        if (!model.containsAttribute("yearForm")) {
            model.addAttribute("yearForm", new AcademicYearForm());
        }
        return "settings/index";
    }

    @PostMapping("/settings/school")
    public String saveSchool(@Valid @ModelAttribute("schoolForm") SchoolForm form, BindingResult result, Model model,
                             RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("types", InstitutionType.values());
            model.addAttribute("years", academicYearService.findAll());
            model.addAttribute("yearForm", new AcademicYearForm());
            return "settings/index";
        }
        schoolService.update(form);
        redirect.addFlashAttribute("successMessage", "Profile updated.");
        return "redirect:/settings";
    }

    @PostMapping("/settings/years")
    public String saveYear(@Valid @ModelAttribute("yearForm") AcademicYearForm form, BindingResult result,
                           RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("errorMessage", result.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/settings";
        }
        AcademicYear year = academicYearService.save(form);
        redirect.addFlashAttribute("successMessage", "Academic year " + year.getName() + " saved.");
        return "redirect:/settings";
    }

    @PostMapping("/settings/years/{id}/current")
    public String makeCurrent(@PathVariable Long id, RedirectAttributes redirect) {
        academicYearService.makeCurrent(id);
        redirect.addFlashAttribute("successMessage", "Current academic year changed.");
        return "redirect:/settings";
    }

    @GetMapping("/audit")
    public String audit(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "25") int size, Model model) {
        model.addAttribute("logs", auditService.search(PageUtils.normalize(q),
                PageUtils.pageable(page, size, null, Set.of(), Sort.by(Sort.Direction.DESC, "createdAt"))));
        model.addAttribute("q", q);
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("q", q == null ? "" : q)));
        return "audit/list";
    }
}
