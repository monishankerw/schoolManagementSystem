package com.school.controller;

import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.AuditService;
import com.school.tenancy.SchoolDirectory;
import com.school.tenancy.SchoolScope;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * The administrator opens a school and works in it as its owner, then goes back. The school is kept in the sign-in of
 * the session, so every query stays limited to that one school exactly as for its own staff. Both the school's audit log
 * and the administrator's show the visit.
 */
@Controller
public class SchoolVisitController {

    private final SchoolDirectory schools;
    private final AuditService auditService;
    private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

    public SchoolVisitController(SchoolDirectory schools, AuditService auditService) {
        this.schools = schools;
        this.auditService = auditService;
    }

    @PostMapping("/admin/schools/{id}/open")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String open(@PathVariable Long id, @AuthenticationPrincipal SecurityUser administrator, HttpServletRequest request,
                       HttpServletResponse response) {
        SchoolDirectory.Info school = schools.byId(id).filter(s -> !s.platform())
                .orElseThrow(() -> new BusinessException("Institute not found."));
        auditService.log("OPEN", "School", id, "Opened " + school.name() + " (" + school.code() + ")");
        signIn(administrator.visiting(id), request, response);
        SchoolScope.run(id, () -> auditService.log("ADMIN_OPEN", "School", id, "The administrator opened this place"));
        return "redirect:/dashboard";
    }

    @PostMapping("/school-visit/leave")
    public String leave(@AuthenticationPrincipal SecurityUser user, HttpServletRequest request, HttpServletResponse response) {
        if (user == null || !user.isVisiting()) {
            return "redirect:/";
        }
        auditService.log("ADMIN_LEAVE", "School", user.getSchoolId(), "The administrator left this place");
        signIn(user.getAdministrator(), request, response);
        return "redirect:/admin/schools";
    }

    private void signIn(SecurityUser user, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }
}
