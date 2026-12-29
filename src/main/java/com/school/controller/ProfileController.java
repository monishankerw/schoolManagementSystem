package com.school.controller;

import com.school.dto.PasswordChangeForm;
import com.school.security.CurrentUserService;
import com.school.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The signed-in user's own profile and password. Available to every role. */
@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final CurrentUserService currentUserService;
    private final UserService userService;
    private final com.school.service.OtpService otpService;
    private final com.school.service.MediaService mediaService;

    public ProfileController(CurrentUserService currentUserService, UserService userService,
                             com.school.service.OtpService otpService, com.school.service.MediaService mediaService) {
        this.mediaService = mediaService;
        this.currentUserService = currentUserService;
        this.userService = userService;
        this.otpService = otpService;
    }

    @GetMapping
    public String profile(Model model) {
        com.school.entity.User user = currentUserService.requireCurrentUser();
        com.school.dto.ProfileForm form = new com.school.dto.ProfileForm();
        form.setEmail(user.getEmail());
        form.setPhone(user.getPhone());
        model.addAttribute("profileForm", form);
        model.addAttribute("user", user);
        return "profile/index";
    }

    @PostMapping
    public String update(@Valid @ModelAttribute("profileForm") com.school.dto.ProfileForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                userService.updateOwnProfile(form);
                redirect.addFlashAttribute("successMessage", "Profile saved.");
                return "redirect:/profile";
            } catch (com.school.exception.BusinessException e) {
                result.reject("profile", e.getMessage());
            }
        }
        model.addAttribute("user", currentUserService.requireCurrentUser());
        return "profile/index";
    }

    @PostMapping("/photo")
    public String photo(@org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file,
                        RedirectAttributes redirect) throws java.io.IOException {
        mediaService.uploadOwnPhoto(file.getBytes(), file.getOriginalFilename());
        redirect.addFlashAttribute("successMessage", "Photo saved.");
        return "redirect:/profile";
    }

    @PostMapping("/photo/remove")
    public String removePhoto(RedirectAttributes redirect) {
        mediaService.removeOwnPhoto();
        redirect.addFlashAttribute("successMessage", "Photo removed.");
        return "redirect:/profile";
    }

    /** Opened after signing in while the address is not confirmed, and from the profile. */
    @GetMapping("/verify-email")
    public String verifyEmailForm(Model model) {
        com.school.entity.User user = currentUserService.requireCurrentUser();
        if (user.getEmail() == null || user.isEmailVerified()) {
            return "redirect:/profile";
        }
        model.addAttribute("email", user.getEmail());
        model.addAttribute("canSend", otpService.canSendEmail());
        return "profile/verify-email";
    }

    @PostMapping("/email/send-code")
    public String sendEmailCode(RedirectAttributes redirect) {
        try {
            otpService.sendEmailVerification();
            redirect.addFlashAttribute("successMessage", "A 6-digit code has been sent to your email address. It is valid for "
                    + com.school.service.OtpService.EXPIRY_MINUTES + " minutes.");
            redirect.addFlashAttribute("codeSent", true);
        } catch (com.school.exception.BusinessException | com.school.exception.RateLimitExceededException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/profile/verify-email";
    }

    @PostMapping("/email/verify")
    public String verifyEmail(@org.springframework.web.bind.annotation.RequestParam String code, RedirectAttributes redirect) {
        try {
            otpService.verifyEmail(code);
            redirect.addFlashAttribute("successMessage", "Your email address is verified.");
            return "redirect:/profile";
        } catch (com.school.exception.BusinessException | com.school.exception.RateLimitExceededException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
            redirect.addFlashAttribute("codeSent", true);
        }
        return "redirect:/profile/verify-email";
    }

    @GetMapping("/password")
    public String passwordForm(Model model) {
        model.addAttribute("passwordForm", new PasswordChangeForm());
        return "profile/password";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeForm form, BindingResult result,
                                 RedirectAttributes redirect, jakarta.servlet.http.HttpServletRequest request,
                                 jakarta.servlet.http.HttpServletResponse response) {
        if (result.hasErrors()) {
            return "profile/password";
        }
        boolean first = currentUserService.principal().map(com.school.security.SecurityUser::isMustChangePassword).orElse(false);
        try {
            com.school.security.SessionPrincipal.replace(userService.changeOwnPassword(form), request, response);
        } catch (com.school.exception.BusinessException e) {
            result.reject("password", e.getMessage());
            return "profile/password";
        }
        redirect.addFlashAttribute("successMessage", "Password changed successfully.");
        return first ? "redirect:/" : "redirect:/profile";
    }
}
