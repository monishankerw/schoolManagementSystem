package com.school.api;

import com.school.dto.AcademicResponses.ClassResponse;
import com.school.dto.AcademicResponses.SectionResponse;
import com.school.dto.AcademicResponses.SubjectResponse;
import com.school.dto.AcademicResponses.TeacherOption;
import com.school.dto.SchoolClassForm;
import com.school.dto.SectionForm;
import com.school.dto.SubjectForm;
import com.school.service.AcademicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

/**
 * Classes, sections and subjects API. Used by the JSP pages (same-origin fetch with the session cookie and CSRF
 * header) and by external clients (JWT bearer token). Read: OWNER, PRINCIPAL, TEACHER. Write: OWNER, PRINCIPAL.
 * <pre>
 * GET    /api/academics/classes            GET /api/academics/classes/{id}
 * POST   /api/academics/classes            PUT /api/academics/classes/{id}      DELETE /api/academics/classes/{id}
 * GET    /api/academics/sections?classId=  GET /api/academics/sections/{id}
 * POST   /api/academics/sections           PUT /api/academics/sections/{id}     DELETE /api/academics/sections/{id}
 * GET    /api/academics/subjects?classId=  GET /api/academics/subjects/{id}
 * POST   /api/academics/subjects           PUT /api/academics/subjects/{id}     DELETE /api/academics/subjects/{id}
 * GET    /api/academics/teachers           active teachers (class-teacher dropdown)
 * </pre>
 * Errors: 400 with "errors": {field: message} for validation, 400/409 with "detail" for business rules.
 */
@RestController
@RequestMapping("/api/academics")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class AcademicApiController {

    private static final String WRITE = "hasAnyRole('OWNER','PRINCIPAL')";

    private final AcademicService academicService;

    public AcademicApiController(AcademicService academicService) {
        this.academicService = academicService;
    }

    // ---------- Classes ----------

    @GetMapping("/classes")
    public List<ClassResponse> classes() {
        return academicService.allClasses().stream().map(ClassResponse::of).toList();
    }

    @GetMapping("/classes/{id}")
    public ClassResponse getClass(@PathVariable Long id) {
        return ClassResponse.of(academicService.getClass(id));
    }

    @PostMapping("/classes")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.CREATED)
    public ClassResponse createClass(@Valid @RequestBody SchoolClassForm form) {
        form.setId(null);
        return ClassResponse.of(academicService.saveClass(form));
    }

    @PutMapping("/classes/{id}")
    @PreAuthorize(WRITE)
    public ClassResponse updateClass(@PathVariable Long id, @Valid @RequestBody SchoolClassForm form) {
        form.setId(id);
        return ClassResponse.of(academicService.saveClass(form));
    }

    @DeleteMapping("/classes/{id}")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteClass(@PathVariable Long id) {
        academicService.deleteClass(id);
    }

    // ---------- Sections ----------

    @GetMapping("/sections")
    public List<SectionResponse> sections(@RequestParam(required = false) Long classId) {
        return academicService.allSections().stream()
                .filter(s -> classId == null || s.getSchoolClass().getId().equals(classId))
                .map(SectionResponse::of).toList();
    }

    @GetMapping("/sections/{id}")
    public SectionResponse getSection(@PathVariable Long id) {
        return SectionResponse.of(academicService.getSection(id));
    }

    @PostMapping("/sections")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.CREATED)
    public SectionResponse createSection(@Valid @RequestBody SectionForm form) {
        form.setId(null);
        return SectionResponse.of(academicService.saveSection(form));
    }

    @PutMapping("/sections/{id}")
    @PreAuthorize(WRITE)
    public SectionResponse updateSection(@PathVariable Long id, @Valid @RequestBody SectionForm form) {
        form.setId(id);
        return SectionResponse.of(academicService.saveSection(form));
    }

    @DeleteMapping("/sections/{id}")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSection(@PathVariable Long id) {
        academicService.deleteSection(id);
    }

    // ---------- Subjects ----------

    @GetMapping("/subjects")
    public List<SubjectResponse> subjects(@RequestParam(required = false) Long classId) {
        return (classId == null ? academicService.allSubjects() : academicService.subjectsOfClass(classId))
                .stream().map(SubjectResponse::of).toList();
    }

    @GetMapping("/subjects/{id}")
    public SubjectResponse getSubject(@PathVariable Long id) {
        return SubjectResponse.of(academicService.getSubject(id));
    }

    @PostMapping("/subjects")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectResponse createSubject(@Valid @RequestBody SubjectForm form) {
        form.setId(null);
        return SubjectResponse.of(academicService.saveSubject(form));
    }

    @PutMapping("/subjects/{id}")
    @PreAuthorize(WRITE)
    public SubjectResponse updateSubject(@PathVariable Long id, @Valid @RequestBody SubjectForm form) {
        form.setId(id);
        return SubjectResponse.of(academicService.saveSubject(form));
    }

    @DeleteMapping("/subjects/{id}")
    @PreAuthorize(WRITE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSubject(@PathVariable Long id) {
        academicService.deleteSubject(id);
    }

    @GetMapping("/teachers")
    public List<TeacherOption> teachers() {
        return academicService.activeTeachers().stream().map(TeacherOption::of).toList();
    }
}
