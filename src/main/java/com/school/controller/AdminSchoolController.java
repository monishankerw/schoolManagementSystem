package com.school.controller;

import com.school.dto.OwnerForm;
import com.school.dto.SchoolForm;
import com.school.entity.School;
import com.school.tenancy.SchoolSupportService;
import com.school.entity.enums.InstitutionType;
import com.school.dto.SchoolRegistrationForm;
import com.school.exception.BusinessException;
import com.school.tenancy.PlatformService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** The administrator adds schools, pauses or blocks them, and looks after their profile and owner accounts. */
@Controller
@RequestMapping("/admin/schools")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminSchoolController {

    /** States, then union territories. */
    static final List<String> STATES = List.of("Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar",
            "Chhattisgarh", "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand", "Karnataka", "Kerala",
            "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Punjab",
            "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand", "West Bengal",
            "Andaman and Nicobar Islands", "Chandigarh", "Dadra and Nagar Haveli and Daman and Diu", "Delhi",
            "Jammu and Kashmir", "Ladakh", "Lakshadweep", "Puducherry");
    private static final List<String> BOARDS = List.of("CBSE", "CISCE (ICSE/ISC)", "State board", "NIOS", "IB",
            "Cambridge (IGCSE)", "UGC university", "State university", "Autonomous college", "AICTE", "None", "Other");

    private final PlatformService platformService;
    private final SchoolSupportService support;

    public AdminSchoolController(PlatformService platformService, SchoolSupportService support) {
        this.support = support;
        this.platformService = platformService;
    }

    @GetMapping
    public String list(Model model) {
        List<PlatformService.Row> all = platformService.list();
        model.addAttribute("schools", all);
        model.addAttribute("totals", PlatformService.totals(all));
        return "admin/schools";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("schoolForm", new SchoolRegistrationForm());
        return form(model);
    }

    @PostMapping
    public String add(@Valid @ModelAttribute("schoolForm") SchoolRegistrationForm form, BindingResult result, Model model,
                      RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return form(model);
        }
        PlatformService.NewSchool created;
        try {
            created = platformService.add(form);
        } catch (BusinessException e) {
            result.reject("school", e.getMessage());
            return form(model);
        }
        support.sendActivation(created.schoolId(), created.ownerId());
        redirect.addFlashAttribute("newCode", created.code());
        redirect.addFlashAttribute("newUsername", created.adminUsername());
        redirect.addFlashAttribute("newPassword", created.temporaryPassword());
        redirect.addFlashAttribute("successMessage", "Added.");
        return "redirect:/admin/schools";
    }

    @PostMapping("/{id}/access")
    public String access(@PathVariable Long id, @RequestParam PlatformService.Access access,
                         @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        platformService.setAccess(id, access, reason);
        redirect.addFlashAttribute("successMessage", switch (access) {
            case ACTIVE -> "Access resumed.";
            case INACTIVE -> "Access paused.";
            case BLOCKED -> "Blocked.";
        });
        return "redirect:/admin/schools";
    }

    // ---------- One school ----------

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        School place = support.school(id);
        if (!model.containsAttribute("editForm")) {
            model.addAttribute("editForm", SchoolForm.of(place));
        }
        model.addAttribute("place", place);
        model.addAttribute("owners", support.owners(id));
        model.addAttribute("types", InstitutionType.values());
        return "admin/school";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("editForm") SchoolForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return detail(id, model);
        }
        support.update(id, form);
        redirect.addFlashAttribute("successMessage", "Saved.");
        return "redirect:/admin/schools/" + id;
    }

    @PostMapping("/{id}/owners")
    public String addOwner(@PathVariable Long id, @Valid OwnerForm form, BindingResult result, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("errorMessage", result.getAllErrors().get(0).getDefaultMessage());
        } else {
            try {
                showOnce(redirect, form.username().trim(), support.addOwner(id, form.username().trim(), form.fullName().trim(), form.emailOrNull()));
            } catch (BusinessException e) {
                redirect.addFlashAttribute("errorMessage", e.getMessage());
            }
        }
        return "redirect:/admin/schools/" + id;
    }

    @PostMapping("/{id}/owners/{userId}/reset-password")
    public String resetPassword(@PathVariable Long id, @PathVariable Long userId, @RequestParam String username, RedirectAttributes redirect) {
        showOnce(redirect, username, support.resetPassword(id, userId));
        return "redirect:/admin/schools/" + id;
    }

    @PostMapping("/{id}/owners/{userId}/toggle")
    public String toggleOwner(@PathVariable Long id, @PathVariable Long userId, RedirectAttributes redirect) {
        support.toggle(id, userId);
        redirect.addFlashAttribute("successMessage", "Account status changed.");
        return "redirect:/admin/schools/" + id;
    }

    private static void showOnce(RedirectAttributes redirect, String username, String password) {
        redirect.addFlashAttribute("newUsername", username);
        redirect.addFlashAttribute("newPassword", password);
    }

    private String form(Model model) {
        model.addAttribute("states", STATES);
        model.addAttribute("types", InstitutionType.values());
        model.addAttribute("boards", BOARDS);
        return "admin/school-form";
    }
}
