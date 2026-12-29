package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

/** School profile, academic years, audit trail and the dashboard figures. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('OWNER')")
public class SettingsApiController {

    private final SchoolService schools;
    private final AcademicYearService years;
    private final AuditService audit;
    private final DashboardService dashboard;

    public SettingsApiController(SchoolService schools, AcademicYearService years, AuditService audit, DashboardService dashboard) {
        this.schools = schools;
        this.years = years;
        this.audit = audit;
        this.dashboard = dashboard;
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT','LIBRARIAN')")
    public DashboardStats dashboard() {
        return dashboard.stats();
    }

    @GetMapping("/settings/school")
    @Transactional(readOnly = true)
    public SchoolView school() {
        return SchoolView.of(schools.getSchool());
    }

    @PutMapping("/settings/school")
    public SchoolView updateSchool(@Valid @RequestBody SchoolForm form) {
        return SchoolView.of(schools.update(form));
    }

    @GetMapping("/settings/years")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT')")
    public List<YearView> years() {
        return years.findAll().stream().map(YearView::of).toList();
    }

    @PostMapping("/settings/years")
    @ResponseStatus(HttpStatus.CREATED)
    public YearView createYear(@Valid @RequestBody AcademicYearForm form) {
        form.setId(null);
        return YearView.of(years.save(form));
    }

    @PutMapping("/settings/years/{id}")
    public YearView updateYear(@PathVariable Long id, @Valid @RequestBody AcademicYearForm form) {
        form.setId(id);
        return YearView.of(years.save(form));
    }

    @PostMapping("/settings/years/{id}/current")
    public YearView makeCurrent(@PathVariable Long id) {
        years.makeCurrent(id);
        return YearView.of(years.get(id));
    }

    @GetMapping("/audit")
    @Transactional(readOnly = true)
    public PageView<AuditView> audit(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(audit.search(PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "createdAt"))), AuditView::of);
    }
}
