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
import org.springframework.web.bind.annotation.DeleteMapping;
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

/** Students. Photos: see {@link MediaApiController}. */
@RestController
@RequestMapping("/api/students")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT')")
public class StudentApiController {

    private final StudentService students;
    private final FeeService fees;
    private final SchoolContext school;

    public StudentApiController(StudentService students, FeeService fees, SchoolContext school) {
        this.students = students;
        this.fees = fees;
        this.school = school;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageView<StudentView> list(@RequestParam(required = false) String q, @RequestParam(required = false) Long classId, @RequestParam(required = false) Long sectionId, @RequestParam(required = false) StudentStatus status, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return PageView.of(students.search(PageUtils.normalize(q), classId, sectionId, status, PageUtils.pageable(page, size, sort,
                Set.of("admissionNo", "firstName", "admissionDate", "rollNumber", "status"), Sort.by("firstName", "lastName"))), StudentView::of);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public StudentView get(@PathVariable Long id) {
        return StudentView.of(students.get(id));
    }

    @GetMapping("/{id}/fees")
    @Transactional(readOnly = true)
    public List<DueView> dues(@PathVariable Long id) {
        return fees.duesForStudent(students.get(id)).stream().map(DueView::of).toList();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentView create(@Valid @RequestBody StudentForm form) {
        form.setId(null);
        return StudentView.of(students.get(students.admit(form).getId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public StudentView update(@PathVariable Long id, @Valid @RequestBody StudentForm form) {
        form.setId(id);
        students.update(id, form);
        return StudentView.of(students.get(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        students.delete(id);
    }

    @PostMapping("/{id}/logins")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public List<LoginView> createLogins(@PathVariable Long id) {
        return students.createPortalAccounts(id).entrySet().stream()
                .map(e -> new LoginView(school.currentSchool().getCode(), e.getKey(), e.getValue())).toList();
    }
}
