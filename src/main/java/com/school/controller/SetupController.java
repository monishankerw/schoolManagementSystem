package com.school.controller;

import com.school.dto.auth.FirstAccountForm;
import com.school.exception.BusinessException;
import com.school.exception.RateLimitExceededException;
import com.school.service.FirstAccountService;
import com.school.service.FirstAccountService.Kind;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * First-run pages: /setup creates the first owner, /setup/admin the administrator. Details, then the code sent by
 * email. Each page is closed once its account exists.
 */
@Controller
public class SetupController {

    private final FirstAccountService service;

    public SetupController(FirstAccountService service) {
        this.service = service;
    }

    @GetMapping({"/setup", "/setup/admin"})
    public String form(Model model, HttpServletRequest request) {
        Kind kind = kind(request);
        if (!service.isRequired(kind)) {
            return signIn(kind, false);
        }
        FirstAccountForm form = new FirstAccountForm();
        form.setUsername(kind.getSuggestedUsername());
        model.addAttribute("accountForm", form);
        describe(model, kind, request);
        return "setup";
    }

    @PostMapping({"/setup", "/setup/admin"})
    public String begin(@Valid @ModelAttribute("accountForm") FirstAccountForm form, BindingResult result, Model model,
                        HttpServletRequest request) {
        Kind kind = kind(request);
        if (!service.isRequired(kind)) {
            return signIn(kind, false);
        }
        describe(model, kind, request);
        if (result.hasErrors()) {
            return "setup";
        }
        try {
            request.getSession().setAttribute(pending(kind), service.begin(kind, form, request));
        } catch (BusinessException | RateLimitExceededException e) {
            model.addAttribute("setupError", e.getMessage());
            return "setup";
        }
        return "redirect:" + path(kind) + "/verify";
    }

    @GetMapping({"/setup/verify", "/setup/admin/verify"})
    public String verifyForm(Model model, HttpServletRequest request) {
        Kind kind = kind(request);
        if (!service.isRequired(kind)) {
            return signIn(kind, false);
        }
        FirstAccountService.Status status = service.status(kind, id(kind, request.getSession()));
        if (status == null) {
            return "redirect:" + path(kind);
        }
        model.addAttribute("pending", status);
        model.addAttribute("minutes", FirstAccountService.CODE_MINUTES);
        describe(model, kind, request);
        return "setup-verify";
    }

    @PostMapping({"/setup/verify", "/setup/admin/verify"})
    public String verify(@RequestParam String code, HttpServletRequest request, RedirectAttributes redirect) {
        Kind kind = kind(request);
        if (!service.isRequired(kind)) {
            return signIn(kind, false);
        }
        try {
            service.finish(kind, id(kind, request.getSession()), code);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("setupError", e.getMessage());
            return "redirect:" + path(kind) + "/verify";
        }
        request.getSession().removeAttribute(pending(kind));
        return kind == Kind.OWNER ? "redirect:" + service.ownersSignInPath() + "?setup" : signIn(kind, true);
    }

    @PostMapping({"/setup/resend", "/setup/admin/resend"})
    public String resend(HttpServletRequest request, RedirectAttributes redirect) {
        Kind kind = kind(request);
        try {
            service.resend(kind, id(kind, request.getSession()));
            redirect.addFlashAttribute("codeSent", true);
        } catch (BusinessException | RateLimitExceededException e) {
            redirect.addFlashAttribute("setupError", e.getMessage());
        }
        return "redirect:" + path(kind) + "/verify";
    }

    private void describe(Model model, Kind kind, HttpServletRequest request) {
        model.addAttribute("kind", kind);
        model.addAttribute("setupPath", path(kind));
        model.addAttribute("allowed", service.isAllowedFrom(kind, request));
    }

    private static Kind kind(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/setup/admin") ? Kind.SUPER_ADMIN : Kind.OWNER;
    }

    private static String path(Kind kind) {
        return kind == Kind.SUPER_ADMIN ? "/setup/admin" : "/setup";
    }

    private static String signIn(Kind kind, boolean created) {
        String url = kind == Kind.SUPER_ADMIN ? "redirect:/login?school=PLATFORM" : "redirect:/login";
        return created ? url + (kind == Kind.SUPER_ADMIN ? "&setup" : "?setup") : url;
    }

    private static String pending(Kind kind) {
        return "setup." + kind;
    }

    private static String id(Kind kind, HttpSession session) {
        return (String) session.getAttribute(pending(kind));
    }
}
