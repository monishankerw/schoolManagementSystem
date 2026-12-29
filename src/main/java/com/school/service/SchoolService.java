package com.school.service;

import com.school.tenancy.CurrentSchool;
import com.school.tenancy.PerSchoolCache;
import java.time.Duration;
import com.school.dto.SchoolForm;
import com.school.entity.School;
import com.school.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile of the current school (name, address, branding) used on every page and document. */
@Service
public class SchoolService {

    private final AuditService auditService;
    private final SchoolContext schoolContext;
    private final PerSchoolCache<School> cached;

    public SchoolService(SchoolContext schoolContext, CurrentSchool currentSchool, AuditService auditService) {
        this.schoolContext = schoolContext;
        this.auditService = auditService;
        this.cached = new PerSchoolCache<>(currentSchool, Duration.ofSeconds(60),
                () -> schoolContext.findCurrentSchool().orElse(null));
    }

    /** School profile for display, from memory (detached: change it through {@link #update}). */
    public School getSchool() {
        return cached.get();
    }

    @Transactional
    public School update(SchoolForm form) {
        School school = schoolContext.findCurrentSchool()
                .orElseThrow(() -> new ResourceNotFoundException("School profile is missing"));
        if (form.getType() != null) {
            school.setType(form.getType());
        }
        school.setName(form.getName().trim());
        school.setBoard(form.getBoard());
        school.setAffiliationNo(form.getAffiliationNo());
        school.setAddress(form.getAddress());
        school.setCity(form.getCity());
        school.setState(form.getState());
        school.setPincode(form.getPincode());
        school.setPhone(form.getPhone());
        school.setEmail(form.getEmail());
        school.setWebsite(form.getWebsite());
        school.setPrincipalName(form.getPrincipalName());
        school.setLogoUrl(form.getLogoUrl());
        cached.invalidate();
        auditService.log("UPDATE", "School", school.getId(), "School profile updated");
        return school;
    }
}
