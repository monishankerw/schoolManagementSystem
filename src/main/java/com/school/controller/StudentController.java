package com.school.controller;

import org.springframework.transaction.annotation.Transactional;
import com.school.dto.StudentForm;
import com.school.entity.AcademicYear;
import com.school.entity.Student;
import com.school.entity.enums.Gender;
import com.school.entity.enums.StudentStatus;
import com.school.service.AcademicService;
import com.school.service.AcademicYearService;
import com.school.service.FeeService;
import com.school.service.StudentService;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/students")
public class StudentController {

    private static final Set<String> SORTABLE = Set.of("admissionNo", "firstName", "admissionDate", "rollNumber", "status");
    private static final Sort DEFAULT_SORT = Sort.by("firstName").and(Sort.by("lastName"));

    private final com.school.service.DocumentService documents;
    private final com.school.service.PermissionService permissions;
    private final StudentService studentService;
    private final AcademicService academicService;
    private final AcademicYearService academicYearService;
    private final FeeService feeService;
    private final com.school.service.MediaService mediaService;

    private final com.school.service.LoginMailNotes mailNotes;

    public StudentController(StudentService studentService, AcademicService academicService,
                             AcademicYearService academicYearService, FeeService feeService,
                             com.school.service.MediaService mediaService,
            com.school.service.DocumentService documents, com.school.service.PermissionService permissions, com.school.service.LoginMailNotes mailNotes) {
        this.mailNotes = mailNotes;
        this.documents = documents;
        this.permissions = permissions;
        this.studentService = studentService;
        this.academicService = academicService;
        this.academicYearService = academicYearService;
        this.feeService = feeService;
        this.mediaService = mediaService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Long classId,
                       @RequestParam(required = false) Long sectionId,
                       @RequestParam(required = false) StudentStatus status,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(required = false) String sort,
                       Model model) {
        Page<Student> students = studentService.search(PageUtils.normalize(q), classId, sectionId, status,
                PageUtils.pageable(page, size, sort, SORTABLE, DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        filters.put("classId", classId);
        filters.put("sectionId", sectionId);
        filters.put("status", status);
        model.addAttribute("students", students);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("sort", sort);
        model.addAttribute("q", q);
        model.addAttribute("classId", classId);
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("status", status);
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("sections", academicService.allSections());
        model.addAttribute("statuses", StudentStatus.values());
        return "student/list";
    }

    @GetMapping("/export")
    public void export(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Long classId,
                       @RequestParam(required = false) Long sectionId,
                       @RequestParam(required = false) StudentStatus status,
                       HttpServletResponse response) throws IOException {
        Page<Student> all = studentService.search(PageUtils.normalize(q), classId, sectionId, status,
                PageRequest.of(0, 5000, DEFAULT_SORT));
        List<List<Object>> rows = new ArrayList<>();
        for (Student s : all) {
            rows.add(List.of(s.getAdmissionNo(), s.getFullName(), s.getSection().getDisplayName(),
                    s.getRollNumber() == null ? "" : s.getRollNumber(), s.getGender().name(), s.getDateOfBirth(),
                    s.getParent() != null ? s.getParent().getDisplayName() : "",
                    s.getParent() != null ? s.getParent().getPrimaryPhone() : "",
                    s.getAdmissionDate(), s.getStatus().name()));
        }
        ExcelExporter.writeToResponse(response, "students-" + LocalDate.now() + ".xlsx", "Students",
                List.of("Admission No", "Name", "Class/Course", "Roll No", "Gender", "Date of birth", "Parent", "Parent phone",
                        "Admission date", "Status"), rows);
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String newForm(Model model) {
        StudentForm form = new StudentForm();
        form.setAdmissionDate(LocalDate.now());
        model.addAttribute("studentForm", form);
        return formView(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String create(@Valid @ModelAttribute("studentForm") StudentForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return formView(model);
        }
        Student saved = studentService.admit(form);
        redirect.addFlashAttribute("successMessage", "Student " + saved.getFullName() + " admitted with admission no "
                + saved.getAdmissionNo() + ".");
        return "redirect:/students/" + saved.getId();
    }

    @Transactional(readOnly = true)
    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model, jakarta.servlet.http.HttpServletRequest request) {
        Student student = studentService.get(id);
        model.addAttribute("student", student);
        model.addAttribute("admission", studentService.admissionOf(id));
        model.addAttribute("dues", feeService.duesForStudent(student));
        model.addAttribute("payments", feeService.paymentsOf(id));
        AcademicYear year = academicYearService.findCurrent().orElse(null);
        if (year != null) {
            LocalDate to = LocalDate.now().isBefore(year.getEndDate()) ? LocalDate.now() : year.getEndDate();
            model.addAttribute("attendancePercent", studentService.attendancePercent(id, year.getStartDate(), to));
        }
        if (request.isUserInRole("OWNER") || request.isUserInRole("PRINCIPAL") && permissions.of(com.school.entity.enums.RoleName.PRINCIPAL)
                .contains(com.school.entity.enums.Permission.DOCUMENTS)) {
            model.addAttribute("documents", documents.ofStudent(id));
        }
        return "student/view";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("studentForm", studentService.formFor(id));
        return formView(model);
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("studentForm") StudentForm form,
                         BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return formView(model);
        }
        studentService.update(id, form);
        redirect.addFlashAttribute("successMessage", "Student details updated.");
        return "redirect:/students/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('OWNER')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        studentService.delete(id);
        redirect.addFlashAttribute("successMessage", "Student deleted.");
        return "redirect:/students";
    }

    @PostMapping("/{id}/accounts")
    @PreAuthorize("hasRole('OWNER')")
    public String createAccounts(@PathVariable Long id, RedirectAttributes redirect) {
        Map<String, String> created = studentService.createPortalAccounts(id);
        redirect.addFlashAttribute("createdAccounts", created);
        redirect.addFlashAttribute("mailNotes", mailNotes.of(created.keySet()));
        redirect.addFlashAttribute("successMessage", "Portal accounts created. Share the temporary passwords securely.");
        return "redirect:/students/" + id;
    }

    @PostMapping("/{id}/photo")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String uploadPhoto(@PathVariable Long id, @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
                              RedirectAttributes redirect) throws IOException {
        mediaService.uploadStudentPhoto(id, file.getBytes(), file.getOriginalFilename());
        redirect.addFlashAttribute("successMessage", "Photo updated.");
        return "redirect:/students/" + id;
    }

    @PostMapping("/{id}/photo/delete")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String removePhoto(@PathVariable Long id, RedirectAttributes redirect) {
        mediaService.removeStudentPhoto(id);
        redirect.addFlashAttribute("successMessage", "Photo removed.");
        return "redirect:/students/" + id;
    }

    private String formView(Model model) {
        model.addAttribute("sections", academicService.allSections());
        model.addAttribute("genders", Gender.values());
        model.addAttribute("statuses", StudentStatus.values());
        return "student/form";
    }
}
