package com.school.controller;

import com.school.dto.ExamForm;
import com.school.dto.MarksEntryForm;
import com.school.entity.Exam;
import com.school.entity.Result;
import com.school.entity.Subject;
import com.school.entity.enums.ExamType;
import com.school.entity.enums.ResultStatus;
import com.school.service.AcademicService;
import com.school.service.AcademicYearService;
import com.school.service.ExamService;
import com.school.service.ReportCardPdfService;
import com.school.utility.ExcelExporter;
import com.school.utility.JsonUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/exams")
public class ExamController {

    private static final String READ = "hasAnyRole('OWNER','PRINCIPAL','TEACHER')";
    private static final String MANAGE = "hasAnyRole('OWNER','PRINCIPAL')";

    private final ExamService examService;
    private final ReportCardPdfService reportCardPdfService;
    private final AcademicService academicService;
    private final AcademicYearService academicYearService;

    public ExamController(ExamService examService, ReportCardPdfService reportCardPdfService,
                          AcademicService academicService, AcademicYearService academicYearService) {
        this.examService = examService;
        this.reportCardPdfService = reportCardPdfService;
        this.academicService = academicService;
        this.academicYearService = academicYearService;
    }

    @GetMapping
    @PreAuthorize(READ)
    public String list(@RequestParam(required = false) Long yearId, @RequestParam(required = false) Long classId,
                       Model model) {
        Long year = yearId;
        if (year == null) {
            year = academicYearService.findCurrent().map(y -> y.getId()).orElse(null);
        }
        model.addAttribute("exams", examService.search(year, classId));
        model.addAttribute("yearId", year);
        model.addAttribute("classId", classId);
        model.addAttribute("years", academicYearService.findAll());
        model.addAttribute("classes", academicService.allClasses());
        return "examination/list";
    }

    @GetMapping("/new")
    @PreAuthorize(MANAGE)
    public String newForm(Model model) {
        model.addAttribute("examForm", examService.newForm());
        return formView(model);
    }

    @PostMapping
    @PreAuthorize(MANAGE)
    public String create(@Valid @ModelAttribute("examForm") ExamForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        rejectBadDates(form, result);
        if (result.hasErrors()) {
            return formView(model);
        }
        Exam exam = examService.create(form);
        redirect.addFlashAttribute("successMessage", "Exam " + exam.getName() + " created.");
        return "redirect:/exams/" + exam.getId();
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(MANAGE)
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("examForm", examService.formFor(id));
        return formView(model);
    }

    @PostMapping("/{id}")
    @PreAuthorize(MANAGE)
    public String update(@PathVariable Long id, @Valid @ModelAttribute("examForm") ExamForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        form.setId(id);
        rejectBadDates(form, result);
        if (result.hasErrors()) {
            return formView(model);
        }
        examService.update(id, form);
        redirect.addFlashAttribute("successMessage", "Exam updated.");
        return "redirect:/exams/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize(MANAGE)
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        examService.delete(id);
        redirect.addFlashAttribute("successMessage", "Exam deleted.");
        return "redirect:/exams";
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    public String view(@PathVariable Long id, Model model) {
        Exam exam = examService.get(id);
        model.addAttribute("exam", exam);
        model.addAttribute("subjectStatus", examService.marksStatus(id));
        if (exam.isPublished()) {
            List<Result> results = examService.results(id);
            model.addAttribute("results", results);
            long passed = results.stream().filter(r -> r.getStatus() == ResultStatus.PASS).count();
            model.addAttribute("passedCount", passed);
            model.addAttribute("failedCount", results.size() - passed);
            Map<String, Long> dist = examService.gradeDistribution(results);
            Map<String, Object> chart = new LinkedHashMap<>();
            chart.put("type", "bar");
            chart.put("labels", dist.keySet());
            chart.put("datasets", List.of(Map.of("label", "Students", "data", dist.values())));
            model.addAttribute("gradeChartJson", JsonUtils.toJson(chart));
            model.addAttribute("useCharts", true);
        }
        return "examination/view";
    }

    @GetMapping("/{id}/marks")
    @PreAuthorize(READ)
    public String marksSheet(@PathVariable Long id, @RequestParam Long subjectId, Model model) {
        model.addAttribute("marksEntryForm", examService.marksSheet(id, subjectId));
        return marksView(id, subjectId, model);
    }

    @PostMapping("/{id}/marks")
    @PreAuthorize(READ)
    public String saveMarks(@PathVariable Long id, @Valid @ModelAttribute("marksEntryForm") MarksEntryForm form,
                            BindingResult result, Model model, RedirectAttributes redirect) {
        form.setExamId(id);
        if (result.hasErrors()) {
            if (form.getSubjectId() == null) {
                redirect.addFlashAttribute("errorMessage", "Select a subject.");
                return "redirect:/exams/" + id;
            }
            MarksEntryForm fresh = examService.marksSheet(id, form.getSubjectId());
            for (MarksEntryForm.Row posted : form.getRows()) {
                fresh.getRows().stream().filter(r -> r.getStudentId().equals(posted.getStudentId())).findFirst()
                        .ifPresent(r -> {
                            posted.setStudentName(r.getStudentName());
                            posted.setAdmissionNo(r.getAdmissionNo());
                            posted.setRollNumber(r.getRollNumber());
                            posted.setSectionName(r.getSectionName());
                        });
            }
            return marksView(id, form.getSubjectId(), model);
        }
        int saved = examService.saveMarks(form);
        redirect.addFlashAttribute("successMessage", "Marks saved for " + saved + " students.");
        redirect.addAttribute("subjectId", form.getSubjectId());
        return "redirect:/exams/" + id + "/marks";
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize(MANAGE)
    public String publish(@PathVariable Long id, RedirectAttributes redirect) {
        List<Result> results = examService.publish(id);
        redirect.addFlashAttribute("successMessage", "Results published for " + results.size() + " students.");
        return "redirect:/exams/" + id;
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("hasRole('OWNER')")
    public String unpublish(@PathVariable Long id, RedirectAttributes redirect) {
        examService.unpublish(id);
        redirect.addFlashAttribute("successMessage", "Results unpublished. Marks can be corrected now.");
        return "redirect:/exams/" + id;
    }

    @GetMapping("/{id}/results/export")
    @PreAuthorize(READ)
    public void exportResults(@PathVariable Long id, HttpServletResponse response) throws IOException {
        Exam exam = examService.get(id);
        List<Result> results = examService.results(id);
        ExcelExporter.writeToResponse(response, "results-" + exam.getName() + "-" + exam.getSchoolClass().getName() + ".xlsx",
                "Results", examService.resultHeaders(), examService.resultRows(results));
    }

    @GetMapping("/{id}/report-card/{studentId}")
    @PreAuthorize(READ)
    public ResponseEntity<byte[]> reportCard(@PathVariable Long id, @PathVariable Long studentId) {
        byte[] pdf = reportCardPdfService.generate(id, studentId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"report-card-" + id + "-" + studentId + ".pdf\"")
                .body(pdf);
    }

    private String marksView(Long examId, Long subjectId, Model model) {
        Exam exam = examService.get(examId);
        Subject subject = examService.subjectOf(exam, subjectId);
        model.addAttribute("exam", exam);
        model.addAttribute("subject", subject);
        model.addAttribute("subjects", examService.subjectsOf(exam));
        return "examination/marks";
    }

    private void rejectBadDates(ExamForm form, BindingResult result) {
        if (form.getStartDate() != null && form.getEndDate() != null && form.getEndDate().isBefore(form.getStartDate())) {
            result.rejectValue("endDate", "endDate.beforeStart", "End date must be on or after the start date");
        }
    }

    private String formView(Model model) {
        model.addAttribute("years", academicYearService.findAll());
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("examTypes", ExamType.values());
        return "examination/form";
    }
}
