package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.exception.BusinessException;
import com.school.service.*;
import com.school.tenancy.SchoolDirectory;
import com.school.utility.PageUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;

/** Anybody may ask for a login of one school (header X-School-Code); its owner approves or rejects. */
@RestController
@RequestMapping("/api/registration-requests")
public class RegistrationRequestApiController {

    private final RegistrationRequestService requests;
    private final SchoolContext school;
    private final SchoolDirectory schools;

    public RegistrationRequestApiController(RegistrationRequestService requests, SchoolContext school, SchoolDirectory schools) {
        this.requests = requests;
        this.school = school;
        this.schools = schools;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> submit(@Valid @RequestBody AccountRequestForm form, HttpServletRequest request) {
        if (schools.byId(school.currentSchoolId()).filter(s -> !s.platform()).isEmpty()) {
            throw new BusinessException("Choose your school first.");
        }
        if (!requests.isEnabled()) {
            throw new BusinessException("Registration is closed. Please contact the office.");
        }
        requests.submit(form, request.getRemoteAddr());
        return ResponseEntity.accepted().body(Map.of("message", "Request sent. You can sign in after the school approves it."));
    }

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('OWNER')")
    public PageView<RequestView> pending(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(requests.pending(PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())), r -> {
            RegistrationRequest q = r.getRequest();
            return new RequestView(q.getId(), q.getPersonType().name(),
                    q.getFirstName() + (q.getLastName() == null ? "" : " " + q.getLastName()), q.getPhone(), q.getEmail(),
                    q.getAdmissionNo(), q.getUsername(), q.getCreatedAt(), r.getMatch(), r.isApprovable(), r.isChooseRole());
        });
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('OWNER')")
    public Map<String, String> approve(@PathVariable Long id, @RequestParam(required = false) RoleName role) {
        return Map.of("username", requests.approve(id, role));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<Void> reject(@PathVariable Long id) {
        requests.reject(id);
        return ResponseEntity.noContent().build();
    }
}
