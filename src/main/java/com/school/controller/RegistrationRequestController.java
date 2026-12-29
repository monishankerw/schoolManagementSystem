package com.school.controller;

import com.school.dto.AccountRequestForm;
import com.school.entity.enums.Gender;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.RateLimitExceededException;
import com.school.security.SecurityUser;
import com.school.service.RegistrationRequestService;
import com.school.utility.PageUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

/** Public registration request, and the owner's list to approve or reject. */
@Controller
public class RegistrationRequestController {

    private final RegistrationRequestService service;

    public RegistrationRequestController(RegistrationRequestService service) {
        this.service = service;
    }

    @GetMapping("/register/request")
    public String form(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (user != null) {
            return "redirect:/";
        }
        if (!service.isEnabled()) {
            return "redirect:/login";
        }
        model.addAttribute("requestForm", new AccountRequestForm());
        return view(model);
    }

    @PostMapping("/register/request")
    public String submit(@Valid @ModelAttribute("requestForm") AccountRequestForm form, BindingResult result,
                         HttpServletRequest request, Model model) {
        if (!service.isEnabled()) {
            return "redirect:/login";
        }
        if (result.hasErrors()) {
            return view(model);
        }
        try {
            service.submit(form, request.getRemoteAddr());
        } catch (BusinessException | RateLimitExceededException e) {
            model.addAttribute("requestError", e.getMessage());
            return view(model);
        }
        return "redirect:/login?requested";
    }

    private String view(Model model) {
        model.addAttribute("genders", Gender.values());
        return "register-request";
    }

    @GetMapping("/users/requests")
    @PreAuthorize("hasRole('OWNER')")
    public String list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size, Model model) {
        model.addAttribute("requests", service.pending(PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())));
        return "user/requests";
    }

    @PostMapping("/users/requests/{id}/approve")
    @PreAuthorize("hasRole('OWNER')")
    public String approve(@PathVariable Long id, @RequestParam(required = false) RoleName role, RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("successMessage", "Approved. " + service.approve(id, role) + " can sign in now.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/users/requests";
    }

    @PostMapping("/users/requests/{id}/reject")
    @PreAuthorize("hasRole('OWNER')")
    public String reject(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            service.reject(id);
            redirect.addFlashAttribute("successMessage", "Request rejected.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/users/requests";
    }
}
