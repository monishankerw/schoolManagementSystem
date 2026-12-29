package com.school.controller;

import com.school.exception.BusinessException;
import com.school.subscription.SubscriptionRestrictionFilter;
import com.school.subscription.SubscriptionService;
import com.school.subscription.SubscriptionStatus;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Subscription status and license activation (owners). Reachable even when the trial has ended. */
@Controller
@RequestMapping("/subscription")
@PreAuthorize("hasRole('OWNER')")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    public String page(Model model, HttpSession session) {
        model.addAttribute("sub", subscriptionService.currentStatus());
        model.addAttribute("licenses", subscriptionService.licenses());
        model.addAttribute("restricted", Boolean.TRUE.equals(session.getAttribute(SubscriptionRestrictionFilter.RESTRICTED)));
        return "subscription/index";
    }

    @PostMapping("/activate")
    public String activate(@RequestParam String licenseKey, HttpSession session, RedirectAttributes redirect) {
        try {
            SubscriptionStatus status = subscriptionService.activate(licenseKey);
            session.removeAttribute(SubscriptionRestrictionFilter.RESTRICTED);   // full access right away
            redirect.addFlashAttribute("successMessage", status.getPlan() + " subscription active until " + status.getExpiresOn() + ".");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/subscription";
    }
}
