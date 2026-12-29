package com.school.controller;

import com.school.exception.BusinessException;
import com.school.exception.RateLimitExceededException;
import com.school.security.OtpLogin;
import com.school.security.SecurityUser;
import com.school.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Pages to sign in with a code sent by email. The code itself is checked by {@link OtpLogin}. */
@Controller
@RequestMapping("/login/otp")
public class OtpLoginController {

    private final OtpService otpService;

    public OtpLoginController(OtpService otpService) {
        this.otpService = otpService;
    }

    @GetMapping
    public String form(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (user != null) {
            return "redirect:/";
        }
        model.addAttribute("canSend", otpService.canSendEmail());
        return "login-otp";
    }

    /** Also used for "send again": without an address it takes the one from before. */
    @PostMapping
    public String send(@RequestParam(required = false) String email, HttpServletRequest request, RedirectAttributes redirect) {
        HttpSession session = request.getSession();
        Object before = session.getAttribute(OtpLogin.EMAIL);
        String address = StringUtils.hasText(email) ? email.trim() : before == null ? "" : before.toString();
        if (!address.matches("[^@\\s]{1,64}@[^@\\s]{1,255}")) {
            redirect.addFlashAttribute("error", "Enter the email address of your account.");
            return "redirect:/login/otp";
        }
        try {
            otpService.sendLoginCode(address, request.getRemoteAddr());
            redirect.addFlashAttribute("sent", true);
        } catch (RateLimitExceededException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/login/otp";
        }
        session.setAttribute(OtpLogin.EMAIL, address);
        return "redirect:/login/otp/code";
    }

    @GetMapping("/code")
    public String code(HttpSession session, Model model) {
        Object email = session.getAttribute(OtpLogin.EMAIL);
        if (email == null) {
            return "redirect:/login/otp";
        }
        model.addAttribute("canSend", true);
        model.addAttribute("email", email);
        model.addAttribute("minutes", OtpService.EXPIRY_MINUTES);
        model.addAttribute("resendSeconds", OtpService.RESEND_SECONDS);
        return "login-otp";
    }
}
