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

import java.util.Set;

/** Employees and the teacher directory. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')")
public class EmployeeApiController {

    private final EmployeeService employees;

    public EmployeeApiController(EmployeeService employees) {
        this.employees = employees;
    }

    @GetMapping("/employees")
    @Transactional(readOnly = true)
    public PageView<EmployeeView> list(@RequestParam(required = false) String q, @RequestParam(required = false) EmployeeType type, @RequestParam(required = false) EmployeeStatus status, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return PageView.of(employees.search(PageUtils.normalize(q), type, status, PageUtils.pageable(page, size, sort,
                Set.of("employeeCode", "firstName", "designation", "department", "joiningDate", "employeeType", "status"),
                Sort.by("firstName", "lastName"))), EmployeeView::of);
    }

    @GetMapping("/employees/{id}")
    @Transactional(readOnly = true)
    public EmployeeView get(@PathVariable Long id) {
        return EmployeeView.of(employees.get(id));
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeView create(@Valid @RequestBody EmployeeForm form) {
        form.setId(null);
        return EmployeeView.of(employees.get(employees.create(form).getId()));
    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public EmployeeView update(@PathVariable Long id, @Valid @RequestBody EmployeeForm form) {
        form.setId(id);
        employees.update(id, form);
        return EmployeeView.of(employees.get(id));
    }

    @DeleteMapping("/employees/{id}")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        employees.delete(id);
    }

    @GetMapping("/teachers")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT')")
    public PageView<TeacherView> teachers(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(employees.searchTeachers(PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(),
                Sort.by("employee.firstName", "employee.lastName"))), TeacherView::of);
    }

    @GetMapping("/teachers/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT')")
    public TeacherView teacher(@PathVariable Long id) {
        return TeacherView.of(employees.getTeacher(id));
    }
}
