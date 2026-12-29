package com.school.controller;

import com.school.dto.auth.RegistrationForm;
import com.school.dto.auth.RegistrationType;
import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Public web page where parents and students create their portal login. */
@Controller
@RequestMapping("/register")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping
    public String form(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (user != null) {
            return "redirect:/";
        }
        if (!registrationService.isEnabled()) {
            return "redirect:/register/request";   // ask the owner instead
        }
        model.addAttribute("registrationForm", new RegistrationForm());
        return view(model);
    }

    @PostMapping
    public String register(@Valid @ModelAttribute("registrationForm") RegistrationForm form, BindingResult result,
                           Model model) {
        if (!registrationService.isEnabled()) {
            return "redirect:/login";
        }
        if (result.hasErrors()) {
            return view(model);
        }
        try {
            registrationService.register(form);
        } catch (BusinessException e) {
            // Re-render with the message (never echo the password back).
            form.setPassword(null);
            form.setConfirmPassword(null);
            model.addAttribute("registrationError", e.getMessage());
            return view(model);
        }
        return "redirect:/login?registered";
    }

    private String view(Model model) {
        model.addAttribute("registrationEnabled", true);
        model.addAttribute("accountTypes", RegistrationType.values());
        return "register";
    }
}
