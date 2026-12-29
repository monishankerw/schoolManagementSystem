package com.school.controller;

import com.school.dto.EmployeeForm;
import com.school.entity.Employee;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.Gender;
import com.school.entity.enums.RoleName;
import com.school.service.EmployeeService;
import com.school.service.SalaryService;
import com.school.utility.ExcelExporter;
import com.school.utility.PageUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/employees")
public class EmployeeController {

    private static final Set<String> SORTABLE = Set.of("employeeCode", "firstName", "designation", "department",
            "joiningDate", "employeeType", "status");
    private static final Sort DEFAULT_SORT = Sort.by("firstName").and(Sort.by("lastName"));

    private final com.school.service.DocumentService documents;
    private final com.school.service.PermissionService permissions;
    private final EmployeeService employeeService;
    private final SalaryService salaryService;

    private final com.school.service.LoginMailNotes mailNotes;

    public EmployeeController(EmployeeService employeeService, SalaryService salaryService,
            com.school.service.DocumentService documents, com.school.service.PermissionService permissions, com.school.service.LoginMailNotes mailNotes) {
        this.mailNotes = mailNotes;
        this.documents = documents;
        this.permissions = permissions;
        this.employeeService = employeeService;
        this.salaryService = salaryService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) EmployeeType type,
                       @RequestParam(required = false) EmployeeStatus status,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(required = false) String sort,
                       Model model) {
        Page<Employee> employees = employeeService.search(PageUtils.normalize(q), type, status,
                PageUtils.pageable(page, size, sort, SORTABLE, DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        filters.put("type", type);
        filters.put("status", status);
        model.addAttribute("employees", employees);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("sort", sort);
        model.addAttribute("q", q);
        model.addAttribute("type", type);
        model.addAttribute("status", status);
        model.addAttribute("types", EmployeeType.values());
        model.addAttribute("statuses", EmployeeStatus.values());
        return "employee/list";
    }

    @GetMapping("/export")
    public void export(@RequestParam(required = false) String q,
                       @RequestParam(required = false) EmployeeType type,
                       @RequestParam(required = false) EmployeeStatus status,
                       HttpServletResponse response) throws IOException {
        Page<Employee> all = employeeService.search(PageUtils.normalize(q), type, status,
                PageRequest.of(0, 5000, DEFAULT_SORT));
        List<List<Object>> rows = new ArrayList<>();
        for (Employee e : all) {
            List<Object> row = new ArrayList<>();
            row.add(e.getEmployeeCode());
            row.add(e.getFullName());
            row.add(e.getDesignation());
            row.add(e.getDepartment() == null ? "" : e.getDepartment());
            row.add(e.getEmployeeType().name());
            row.add(e.getPhone());
            row.add(e.getEmail() == null ? "" : e.getEmail());
            row.add(e.getJoiningDate());
            row.add(e.getStatus().name());
            rows.add(row);
        }
        ExcelExporter.writeToResponse(response, "employees-" + LocalDate.now() + ".xlsx", "Employees",
                List.of("Code", "Name", "Designation", "Department", "Type", "Phone", "Email", "Joining date", "Status"),
                rows);
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String newForm(Model model) {
        EmployeeForm form = new EmployeeForm();
        form.setJoiningDate(LocalDate.now());
        model.addAttribute("employeeForm", form);
        return formView(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String create(@Valid @ModelAttribute("employeeForm") EmployeeForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return formView(model);
        }
        Employee saved = employeeService.create(form);
        redirect.addFlashAttribute("successMessage", "Employee " + saved.getFullName() + " added with code "
                + saved.getEmployeeCode() + ".");
        return "redirect:/employees/" + saved.getId();
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model, jakarta.servlet.http.HttpServletRequest request) {
        Employee employee = employeeService.get(id);
        model.addAttribute("employee", employee);
        model.addAttribute("teacher", employeeService.teacherOf(id));
        model.addAttribute("salaryStructure", salaryService.structureOf(id));
        model.addAttribute("salaryPayments", salaryService.paymentsOf(id));
        model.addAttribute("loginRoles", Arrays.asList(RoleName.EMPLOYEE, RoleName.ACCOUNTANT, RoleName.LIBRARIAN, RoleName.TEACHER));
        if (request.isUserInRole("OWNER") || request.isUserInRole("PRINCIPAL") && permissions.of(com.school.entity.enums.RoleName.PRINCIPAL)
                .contains(com.school.entity.enums.Permission.DOCUMENTS)) {
            model.addAttribute("documents", documents.ofEmployee(id));
        }
        return "employee/view";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("employeeForm", employeeService.formFor(id));
        return formView(model);
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("employeeForm") EmployeeForm form,
                         BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return formView(model);
        }
        employeeService.update(id, form);
        redirect.addFlashAttribute("successMessage", "Employee details updated.");
        return "redirect:/employees/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('OWNER')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        employeeService.delete(id);
        redirect.addFlashAttribute("successMessage", "Employee deleted.");
        return "redirect:/employees";
    }

    @PostMapping("/{id}/create-login")
    @PreAuthorize("hasRole('OWNER')")
    public String createLogin(@PathVariable Long id, @RequestParam(required = false) RoleName role,
                              RedirectAttributes redirect) {
        String password = employeeService.createLoginAccount(id, role);
        Employee employee = employeeService.get(id);
        redirect.addFlashAttribute("createdAccounts", Map.of(employee.getUser().getUsername(), password));
        redirect.addFlashAttribute("mailNotes", mailNotes.of(java.util.List.of(employee.getUser().getUsername())));
        redirect.addFlashAttribute("successMessage", "Login created. Share the temporary password securely.");
        return "redirect:/employees/" + id;
    }

    private String formView(Model model) {
        model.addAttribute("genders", Gender.values());
        model.addAttribute("types", EmployeeType.values());
        model.addAttribute("statuses", EmployeeStatus.values());
        return "employee/form";
    }
}
