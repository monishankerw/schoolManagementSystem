package com.school.controller;

import com.school.dto.LeaveForm;
import com.school.entity.enums.LeaveStatus;
import com.school.entity.enums.LeaveType;
import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.LeaveService;
import com.school.service.PortalAccessService;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.Set;

/** Everybody asks for leave on the same page; the office and class teachers decide on another one. */
@Controller
@RequestMapping("/leave")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT','LIBRARIAN','EMPLOYEE','STUDENT','PARENT')")
public class LeaveController {

    private final LeaveService leave;
    private final PortalAccessService portalAccess;

    public LeaveController(LeaveService leave, PortalAccessService portalAccess) {
        this.leave = leave;
        this.portalAccess = portalAccess;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String own(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (!model.containsAttribute("leaveForm")) {
            model.addAttribute("leaveForm", new LeaveForm());
        }
        model.addAttribute("requests", leave.own(user));
        model.addAttribute("mayAsk", leave.mayAsk(user));
        model.addAttribute("children", portalAccess.accessibleStudents(user));
        model.addAttribute("types", LeaveType.values());
        return "leave/own";
    }

    @PostMapping
    public String ask(@AuthenticationPrincipal SecurityUser user, @Valid @ModelAttribute("leaveForm") LeaveForm form,
                      BindingResult result, Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                leave.ask(user, form);
                redirect.addFlashAttribute("successMessage", "Request sent.");
                return "redirect:/leave";
            } catch (BusinessException e) {
                result.reject("leave", e.getMessage());
            }
        }
        return own(user, model);
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user, RedirectAttributes redirect) {
        leave.cancel(user, id);
        redirect.addFlashAttribute("successMessage", "Request cancelled.");
        return "redirect:/leave";
    }

    @GetMapping("/requests")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
    @Transactional(readOnly = true)
    public String requests(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) LeaveStatus status,
                           @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size, Model model) {
        model.addAttribute("requests", leave.toDecide(user, status, PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "fromDate", "id"))));
        model.addAttribute("status", status);
        model.addAttribute("statuses", LeaveStatus.values());
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("status", status == null ? "" : status.name())));
        return "leave/requests";
    }

    @PostMapping("/{id}/decide")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
    public String decide(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user, @RequestParam boolean approve,
                         @RequestParam(required = false) String note, RedirectAttributes redirect) {
        try {
            leave.decide(user, id, approve, note);
            redirect.addFlashAttribute("successMessage", approve ? "Leave approved." : "Leave rejected.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/leave/requests";
    }
}
