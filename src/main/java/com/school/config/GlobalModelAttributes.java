package com.school.config;

import com.school.entity.School;
import com.school.entity.enums.InstitutionType;
import org.springframework.ui.Model;
import com.school.service.PageHeaderService;
import com.school.security.SecurityUser;
import com.school.service.AcademicYearService;
import com.school.service.BrandingService;
import com.school.service.SchoolService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every JSP layout needs: school branding, current academic year, logged-in user and unread notifications. */
@ControllerAdvice(basePackages = "com.school.controller")
public class GlobalModelAttributes {

    private final SchoolService schoolService;
    private final AcademicYearService academicYearService;
    private final BrandingService brandingService;
    private final PageHeaderService pageHeaderService;
    private final com.school.service.PermissionService permissionService;

    public GlobalModelAttributes(SchoolService schoolService, AcademicYearService academicYearService,
                                 BrandingService brandingService, PageHeaderService pageHeaderService,
                                 com.school.service.PermissionService permissionService) {
        this.permissionService = permissionService;
        this.schoolService = schoolService;
        this.academicYearService = academicYearService;
        this.brandingService = brandingService;
        this.pageHeaderService = pageHeaderService;
    }

    /** Runs before every page, so school, year and branding come from memory and the rest shares one transaction. */
    @ModelAttribute
    public void addAttributes(@AuthenticationPrincipal SecurityUser user, Model model) {
        model.addAttribute("branding", brandingService.current());
        School school = schoolService.getSchool();
        model.addAttribute("school", school);
        model.addAttribute("terms", school == null ? InstitutionType.SCHOOL : school.getType());
        model.addAttribute("currentYear", academicYearService.findCurrent().orElse(null));
        model.addAttribute("currentUser", user);
        PageHeaderService.Header header = user == null ? null : pageHeaderService.forUser(user);
        model.addAttribute("unreadNotifications", header == null ? 0L : header.unreadNotifications());
        model.addAttribute("currentPhoto", header == null ? null : header.photoUrl());
        model.addAttribute("can", permissionService.forPages(user));
        model.addAttribute("subscription", header == null ? null : header.subscription());
    }
}
