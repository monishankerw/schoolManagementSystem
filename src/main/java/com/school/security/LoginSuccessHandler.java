package com.school.security;

import com.school.service.OtpService;
import com.school.repository.UserRepository;
import com.school.service.AuditService;
import com.school.subscription.SubscriptionRestrictionFilter;
import com.school.subscription.SubscriptionService;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;

/** Records the login time, writes an audit entry and sends portal users to the portal. */
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final SubscriptionService subscriptionService;
    private final OtpService otpService;

    public LoginSuccessHandler(UserRepository userRepository, AuditService auditService,
                               SubscriptionService subscriptionService, OtpService otpService) {
        this.otpService = otpService;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.subscriptionService = subscriptionService;
        setDefaultTargetUrl("/dashboard");
        setRedirectStrategy(new ApiSignIn.Redirects());
    }

    @Override
    @Transactional
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof SecurityUser user) {
            SubscriptionService.LoginDecision decision = subscriptionService.recordLogin(user);
            if (decision == SubscriptionService.LoginDecision.DENIED) {
                // Free trial used up / subscription expired: undo the login.
                new SecurityContextLogoutHandler().logout(request, response, authentication);
                getRedirectStrategy().sendRedirect(request, response, "/login?trialEnded");
                return;
            }
            if (decision == SubscriptionService.LoginDecision.ADMIN_RESTRICTED) {
                request.getSession().setAttribute(SubscriptionRestrictionFilter.RESTRICTED, Boolean.TRUE);
                auditService.log("LOGIN", "User", user.getId(), "Login limited to the subscription page");
                getRedirectStrategy().sendRedirect(request, response, "/subscription");
                return;
            }
            userRepository.updateLastLogin(user.getId(), LocalDateTime.now());
            auditService.log("LOGIN", "User", user.getId(), "Successful login");
            if (user.isMustChangePassword()) {
                getRedirectStrategy().sendRedirect(request, response, "/profile/password?first");
                return;
            }
            if (user.hasRole("SUPER_ADMIN")) {
                getRedirectStrategy().sendRedirect(request, response, "/admin/schools");
                return;
            }
            if (otpService.isVerificationDue(user.getId())) {
                getRedirectStrategy().sendRedirect(request, response, "/profile/verify-email");
                return;
            }
            if (user.isPortalUser()) {
                getRedirectStrategy().sendRedirect(request, response, "/portal");
                return;
            }
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
