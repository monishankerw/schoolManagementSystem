package com.school.controller;

import com.school.dto.SchoolRegistrationForm;
import com.school.entity.enums.InstitutionType;
import com.school.exception.BusinessException;
import com.school.exception.RateLimitExceededException;
import com.school.security.SecurityUser;
import com.school.service.OwnerSignupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

/** Linked from the sign-in page: a new owner registers a new school. Details, then the code sent by email. */
@Controller
@RequestMapping("/register/school")
public class OwnerSignupController {

    private static final String PATH = "/register/school";
    private static final String PENDING = "signup.owner";

    private final OwnerSignupService service;

    public OwnerSignupController(OwnerSignupService service) {
        this.service = service;
    }

    @InitBinder("schoolForm")
    void fields(WebDataBinder binder) {
        binder.setAllowedFields("type", "name", "city", "state", "adminName", "adminUsername", "adminEmail", "adminPassword", "confirmPassword");
    }

    @GetMapping
    public String form(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (user != null || !service.isEnabled()) {
            return user != null ? "redirect:/" : "redirect:/login";
        }
        SchoolRegistrationForm form = new SchoolRegistrationForm();
        form.setAdminUsername("");
        model.addAttribute("schoolForm", form);
        return view(model);
    }

    @PostMapping
    public String begin(@Valid @ModelAttribute("schoolForm") SchoolRegistrationForm form, BindingResult result, Model model,
                        HttpServletRequest request) {
        if (!service.isEnabled()) {
            return "redirect:/login";
        }
        if (!StringUtils.hasText(form.getAdminEmail())) {
            result.rejectValue("adminEmail", "required", "Email is required");
        }
        if (!StringUtils.hasText(form.getAdminPassword())) {
            result.rejectValue("adminPassword", "required", "Password is required");
        }
        if (result.hasErrors()) {
            return view(model);
        }
        try {
            request.getSession().setAttribute(PENDING, service.begin(form, request));
        } catch (BusinessException | RateLimitExceededException e) {
            model.addAttribute("setupError", e.getMessage());
            return view(model);
        }
        return "redirect:" + PATH + "/verify";
    }

    @GetMapping("/verify")
    public String verifyForm(Model model, HttpServletRequest request) {
        var status = service.status(id(request));
        if (status == null) {
            return "redirect:" + PATH;
        }
        model.addAttribute("pending", status);
        model.addAttribute("minutes", OwnerSignupService.CODE_MINUTES);
        model.addAttribute("kind", Map.of("label", "owner"));
        model.addAttribute("setupPath", PATH);
        return "setup-verify";
    }

    @PostMapping("/verify")
    public String verify(@RequestParam String code, HttpServletRequest request, RedirectAttributes redirect) {
        try {
            String signIn = service.finish(id(request), code);
            request.getSession().removeAttribute(PENDING);
            return "redirect:" + signIn + "?setup";
        } catch (BusinessException e) {
            redirect.addFlashAttribute("setupError", e.getMessage());
            return "redirect:" + PATH + "/verify";
        }
    }

    @PostMapping("/resend")
    public String resend(HttpServletRequest request, RedirectAttributes redirect) {
        try {
            service.resend(id(request), request);
            redirect.addFlashAttribute("codeSent", true);
        } catch (BusinessException | RateLimitExceededException e) {
            redirect.addFlashAttribute("setupError", e.getMessage());
        }
        return "redirect:" + PATH + "/verify";
    }

    private static String id(HttpServletRequest request) {
        return (String) request.getSession().getAttribute(PENDING);
    }

    private static String view(Model model) {
        model.addAttribute("types", InstitutionType.values());
        model.addAttribute("states", AdminSchoolController.STATES);
        return "owner-signup";
    }
}
