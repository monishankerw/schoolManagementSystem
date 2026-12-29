package com.school.controller;

import com.school.security.SecurityUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Login page (a controller rather than a view mapping so the page receives the branding images). */
@Controller
public class LoginController {

    private final com.school.service.FirstAccountService setupService;
    private final com.school.tenancy.SchoolDirectory schools;
    private final com.school.service.OtpService otpService;
    private final com.school.tenancy.CurrentSchool currentSchool;
    private final com.school.service.RegistrationService registrationService;
    private final com.school.service.OwnerSignupService ownerSignup;
    private final com.school.service.RegistrationRequestService registrationRequests;

    public LoginController(com.school.service.FirstAccountService setupService,
                           com.school.service.RegistrationService registrationService,
                           com.school.service.RegistrationRequestService registrationRequests, com.school.service.OwnerSignupService ownerSignup,
                           com.school.tenancy.SchoolDirectory schools,
                           com.school.tenancy.CurrentSchool currentSchool,
                           com.school.service.OtpService otpService) {
        this.otpService = otpService;
        this.schools = schools;
        this.currentSchool = currentSchool;
        this.registrationRequests = registrationRequests;
        this.ownerSignup = ownerSignup;
        this.registrationService = registrationService;
        this.setupService = setupService;
    }

    /** A school's own address asks for no code; a wrong code in it is answered by SchoolScopeFilter. */
    @GetMapping({"/login", "/school/{schoolCode}/login", "/admin/login"})
    public String login(@AuthenticationPrincipal SecurityUser user, jakarta.servlet.http.HttpServletRequest request,
                        org.springframework.ui.Model model) {
        if (user != null) {
            return "redirect:/";
        }
        model.addAttribute("setupRequired", setupService.isRequired(com.school.service.FirstAccountService.Kind.OWNER));
        model.addAttribute("registrationEnabled", registrationService.isEnabled());
        model.addAttribute("ownersEnabled", ownerSignup.isEnabled());
        model.addAttribute("requestsEnabled", registrationRequests.isEnabled());
        com.school.tenancy.SchoolDirectory.Info chosen = currentSchool.idOrNull() == null ? null
                : schools.byId(currentSchool.idOrNull()).orElse(null);
        model.addAttribute("superAdminMissing", chosen != null && chosen.platform() && !schools.superAdminExists());
        boolean named = org.springframework.util.StringUtils.hasText(request.getParameter("school"));
        boolean ownAddress = named || !"/login".equals(request.getRequestURI().substring(request.getContextPath().length()));
        model.addAttribute("askSchool", chosen == null || !ownAddress);   // the username and password then find the school
        String next = request.getParameter("chooseSchool");
        model.addAttribute("nextPage", com.school.tenancy.SchoolScopeFilter.NEXT.contains(String.valueOf(next)) ? next : "/login");
        model.addAttribute("schoolCode", chosen == null ? "" : chosen.code());
        model.addAttribute("schoolName", chosen == null || chosen.platform() || !ownAddress ? "" : chosen.name());
        model.addAttribute("platformChosen", chosen != null && chosen.platform());
        model.addAttribute("otpEnabled", chosen != null && otpService.canSendEmail());
        model.addAttribute("schoolChosen", chosen != null && !chosen.platform());
        return "login";
    }

    /**
     * Logout itself is POST-only (CSRF-protected). A GET (typed URL, old bookmark) just goes to the right page instead
     * of being remembered as the post-login destination and ending on a 404.
     */
    @GetMapping("/logout")
    public String logoutGet(@AuthenticationPrincipal SecurityUser user) {
        return user != null ? "redirect:/" : "redirect:/login";
    }
}
