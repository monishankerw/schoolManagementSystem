package com.school.api;

import com.school.tenancy.SchoolSupportService;
import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import com.school.tenancy.PlatformService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The administrator lists, adds, pauses and resumes schools. Sign in with X-School-Code: PLATFORM. */
@RestController
@RequestMapping("/api/admin/schools")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminSchoolApiController {

    private final PlatformService platform;
    private final SchoolSupportService support;
    private final com.school.tenancy.SchoolCleanService cleaner;

    public AdminSchoolApiController(PlatformService platform, SchoolSupportService support,
                                    com.school.tenancy.SchoolCleanService cleaner) {
        this.cleaner = cleaner;
        this.support = support;
        this.platform = platform;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<PlatformService.Row> list() {
        return platform.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView add(@Valid @RequestBody SchoolRegistrationForm form) {
        PlatformService.NewSchool s = platform.add(form);
        support.sendActivation(s.schoolId(), s.ownerId());
        return new LoginView(s.code(), s.adminUsername(), s.temporaryPassword());
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<Void> pause(@PathVariable Long id) {
        platform.setAccess(id, PlatformService.Access.INACTIVE, null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<Void> resume(@PathVariable Long id) {
        platform.setAccess(id, PlatformService.Access.ACTIVE, null);
        return ResponseEntity.noContent().build();
    }

    public record BlockRequest(String reason) {
    }

    @PostMapping("/{id}/block")
    public ResponseEntity<Void> block(@PathVariable Long id, @RequestBody BlockRequest body) {
        platform.setAccess(id, PlatformService.Access.BLOCKED, body.reason());
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}")
    public ResponseEntity<Void> update(@PathVariable Long id, @Valid @RequestBody com.school.dto.SchoolForm form) {
        support.update(id, form);
        return ResponseEntity.noContent().build();
    }

    /** What cleaning would delete, as rows per table. Changes nothing. */
    @GetMapping("/{id}/clean")
    public com.school.tenancy.SchoolCleanService.Summary previewClean(@PathVariable Long id) {
        return cleaner.preview(id);
    }

    /** The institute code of the school and the administrator's own password. */
    public record CleanRequest(@jakarta.validation.constraints.NotBlank String code,
                               @jakarta.validation.constraints.NotBlank String password) {
        @Override
        public String toString() {
            return "CleanRequest[code=" + code + "]";
        }
    }

    /** Deletes the school's records for good; school, owners and set-up stay. */
    @PostMapping("/{id}/clean")
    public com.school.tenancy.SchoolCleanService.Summary clean(@PathVariable Long id, @Valid @RequestBody CleanRequest body) {
        return cleaner.clean(id, body.code(), body.password());
    }

    public record OwnerView(Long id, String username, String fullName, String email, boolean enabled) {
    }

    @GetMapping("/{id}/owners")
    public List<OwnerView> owners(@PathVariable Long id) {
        return support.owners(id).stream()
                .map(u -> new OwnerView(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.isEnabled())).toList();
    }

    @PostMapping("/{id}/owners")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView addOwner(@PathVariable Long id, @Valid @RequestBody com.school.dto.OwnerForm form) {
        String password = support.addOwner(id, form.username().trim(), form.fullName().trim(), form.emailOrNull());
        return new LoginView(null, form.username().trim(), password);
    }

    public record TemporaryPassword(String temporaryPassword) {
    }

    @PostMapping("/{id}/owners/{userId}/reset-password")
    public TemporaryPassword resetPassword(@PathVariable Long id, @PathVariable Long userId) {
        return new TemporaryPassword(support.resetPassword(id, userId));
    }
}
