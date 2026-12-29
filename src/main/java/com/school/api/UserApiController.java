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

/** Logins of the school. Register creates the person together with the username and password, by role. */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('OWNER')")
public class UserApiController {

    private final UserService users;
    private final LoginAccountService logins;
    private final SchoolContext school;

    public UserApiController(UserService users, LoginAccountService logins, SchoolContext school) {
        this.users = users;
        this.logins = logins;
        this.school = school;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageView<UserView> list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return PageView.of(users.search(PageUtils.normalize(q), PageUtils.pageable(page, size, sort,
                Set.of("username", "fullName", "lastLoginAt", "enabled"), Sort.by("username"))), UserView::of);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public UserView get(@PathVariable Long id) {
        return UserView.of(users.get(id));
    }

    @PutMapping("/{id}")
    public UserView update(@PathVariable Long id, @Valid @RequestBody UserForm form) {
        form.setId(id);
        users.save(form);
        return UserView.of(users.get(id));
    }

    @PostMapping("/{id}/toggle")
    public UserView toggle(@PathVariable Long id) {
        users.toggleEnabled(id);
        return UserView.of(users.get(id));
    }

    public record TemporaryPassword(String temporaryPassword) {
    }

    @PostMapping("/{id}/reset-password")
    public TemporaryPassword resetPassword(@PathVariable Long id) {
        return new TemporaryPassword(users.resetPassword(id));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{id}")
    public org.springframework.http.ResponseEntity<Void> delete(@PathVariable Long id) {
        users.delete(id);
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    @PostMapping("/register/student")
    @ResponseStatus(HttpStatus.CREATED)
    public List<LoginView> student(@Valid @RequestBody RegisterStudentForm form) {
        form.setId(null);
        return logins.registerStudent(form).stream().map(this::view).toList();
    }

    @PostMapping("/register/parent")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView parent(@Valid @RequestBody RegisterParentForm form) {
        return view(logins.registerParent(form));
    }

    @PostMapping("/register/teacher")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView teacher(@Valid @RequestBody RegisterEmployeeForm form) {
        form.setId(null);
        form.setEmployeeType(EmployeeType.TEACHING);
        return view(logins.registerEmployee(form));
    }

    @PostMapping("/register/employee")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView employee(@Valid @RequestBody RegisterEmployeeForm form) {
        form.setId(null);
        return view(logins.registerEmployee(form));
    }

    @PostMapping("/register/principal")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView principal(@Valid @RequestBody RegisterOfficeForm form) {
        return view(logins.registerOffice(form, RoleName.PRINCIPAL));
    }

    @PostMapping({"/register/owner", "/register/admin"})
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView admin(@Valid @RequestBody RegisterOfficeForm form) {
        return view(logins.registerOffice(form, RoleName.OWNER));
    }

    @GetMapping("/without-login")
    @Transactional(readOnly = true)
    public PageView<LoginAccountService.Person> withoutLogin(@RequestParam LoginAccountService.PersonType type, @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(logins.withoutLogin(type, PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())), p -> p);
    }

    @PostMapping("/without-login/{type}/{id}")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginView createLogin(@PathVariable LoginAccountService.PersonType type, @PathVariable Long id, @RequestParam(required = false) RoleName role) {
        return view(logins.create(type, id, role));
    }

    private LoginView view(LoginAccountService.NewLogin l) {
        return new LoginView(school.currentSchool().getCode(), l.username(), l.temporaryPassword());
    }
}
