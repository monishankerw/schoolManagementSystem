package com.school.controller;

import com.school.dto.RegisterEmployeeForm;
import com.school.dto.RegisterOfficeForm;
import com.school.dto.RegisterParentForm;
import com.school.dto.RegisterStudentForm;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.Gender;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.service.AcademicService;
import com.school.service.LoginAccountService;
import com.school.service.LoginAccountService.NewLogin;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The owner registers anybody of the school, by role, together with the username and password. */
@Controller
@RequestMapping("/users/register")
@PreAuthorize("hasRole('OWNER')")
public class PersonRegistrationController {

    /** The tabs of the page. EMPLOYEE is office staff: accountant or librarian. */
    public enum RegisterType { STUDENT, PARENT, TEACHER, EMPLOYEE, PRINCIPAL, OWNER }

    private final LoginAccountService loginAccounts;
    private final AcademicService academicService;

    private final com.school.service.LoginMailNotes mailNotes;

    public PersonRegistrationController(LoginAccountService loginAccounts, AcademicService academicService, com.school.service.LoginMailNotes mailNotes) {
        this.mailNotes = mailNotes;
        this.loginAccounts = loginAccounts;
        this.academicService = academicService;
    }

    @GetMapping
    public String form(@RequestParam(defaultValue = "STUDENT") RegisterType type, Model model) {
        switch (type) {
            case STUDENT -> {
                RegisterStudentForm form = new RegisterStudentForm();
                form.setAdmissionDate(LocalDate.now());
                model.addAttribute("registerForm", form);
            }
            case PARENT -> model.addAttribute("registerForm", new RegisterParentForm());
            case PRINCIPAL, OWNER -> model.addAttribute("registerForm", new RegisterOfficeForm());
            case TEACHER, EMPLOYEE -> {
                RegisterEmployeeForm form = new RegisterEmployeeForm();
                form.setEmployeeType(type == RegisterType.TEACHER ? EmployeeType.TEACHING : EmployeeType.NON_TEACHING);
                form.setDesignation(type == RegisterType.TEACHER ? "Teacher" : null);
                form.setJoiningDate(LocalDate.now());
                model.addAttribute("registerForm", form);
            }
        }
        return view(type, model);
    }

    @PostMapping("/student")
    public String student(@Valid @ModelAttribute("registerForm") RegisterStudentForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        return save(RegisterType.STUDENT, result, model, redirect, () -> loginAccounts.registerStudent(form));
    }

    @PostMapping("/parent")
    public String parent(@Valid @ModelAttribute("registerForm") RegisterParentForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        return save(RegisterType.PARENT, result, model, redirect, () -> List.of(loginAccounts.registerParent(form)));
    }

    @PostMapping("/employee")
    public String employee(@Valid @ModelAttribute("registerForm") RegisterEmployeeForm form, BindingResult result,
                           Model model, RedirectAttributes redirect) {
        return save(form.isTeacher() ? RegisterType.TEACHER : RegisterType.EMPLOYEE, result, model, redirect,
                () -> List.of(loginAccounts.registerEmployee(form)));
    }

    @PostMapping("/principal")
    public String principal(@Valid @ModelAttribute("registerForm") RegisterOfficeForm form, BindingResult result,
                            Model model, RedirectAttributes redirect) {
        return save(RegisterType.PRINCIPAL, result, model, redirect,
                () -> List.of(loginAccounts.registerOffice(form, RoleName.PRINCIPAL)));
    }

    @PostMapping("/owner")
    public String owner(@Valid @ModelAttribute("registerForm") RegisterOfficeForm form, BindingResult result,
                        Model model, RedirectAttributes redirect) {
        return save(RegisterType.OWNER, result, model, redirect,
                () -> List.of(loginAccounts.registerOffice(form, RoleName.OWNER)));
    }

    private String save(RegisterType type, BindingResult result, Model model, RedirectAttributes redirect,
                        Supplier<List<NewLogin>> action) {
        if (result.hasErrors()) {
            return view(type, model);
        }
        List<NewLogin> logins;
        try {
            logins = action.get();
        } catch (BusinessException e) {
            // Nothing was saved: show the form again with everything the owner typed.
            result.reject("registration", e.getMessage());
            return view(type, model);
        }
        Map<String, String> created = new LinkedHashMap<>();
        logins.forEach(l -> created.put(l.username(), l.temporaryPassword()));
        redirect.addFlashAttribute("createdAccounts", created);
        redirect.addFlashAttribute("mailNotes", mailNotes.of(created.keySet()));
        redirect.addFlashAttribute("successMessage", "Registered. Share the login details securely.");
        return "redirect:/users/register?type=" + type;
    }

    private String view(RegisterType type, Model model) {
        model.addAttribute("type", type.name());
        model.addAttribute("genders", Gender.values());
        if (type == RegisterType.STUDENT) {
            model.addAttribute("sections", academicService.allSections());
        }
        return "user/register";
    }
}
