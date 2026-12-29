package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.exception.BusinessException;
import com.school.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

/** Exams, marks, results and report cards. Without yearId the current academic year is listed. */
@RestController
@RequestMapping("/api/exams")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class ExamApiController {

    private final ExamService exams;
    private final AcademicYearService years;
    private final ReportCardPdfService reportCards;

    public ExamApiController(ExamService exams, AcademicYearService years, ReportCardPdfService reportCards) {
        this.exams = exams;
        this.years = years;
        this.reportCards = reportCards;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ExamView> list(@RequestParam(required = false) Long yearId, @RequestParam(required = false) Long classId) {
        Long year = yearId != null ? yearId : years.findCurrent().map(AcademicYear::getId).orElse(null);
        return exams.search(year, classId).stream().map(ExamView::of).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ExamView get(@PathVariable Long id) {
        return ExamView.of(exams.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public ExamView create(@Valid @RequestBody ExamForm form) {
        form.setId(null);
        requireDates(form);
        return ExamView.of(exams.get(exams.create(form).getId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public ExamView update(@PathVariable Long id, @Valid @RequestBody ExamForm form) {
        form.setId(id);
        requireDates(form);
        exams.update(id, form);
        return ExamView.of(exams.get(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        exams.delete(id);
    }

    @GetMapping("/{id}/marks-status")
    @Transactional(readOnly = true)
    public List<MarksStatusView> marksStatus(@PathVariable Long id) {
        return exams.marksStatus(id).stream().map(MarksStatusView::of).toList();
    }

    @GetMapping("/{id}/marks")
    @Transactional(readOnly = true)
    public MarksEntryForm marks(@PathVariable Long id, @RequestParam Long subjectId) {
        return exams.marksSheet(id, subjectId);
    }

    @PutMapping("/{id}/marks")
    public Count saveMarks(@PathVariable Long id, @Valid @RequestBody MarksEntryForm form) {
        form.setExamId(id);
        return new Count(exams.saveMarks(form));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public Count publish(@PathVariable Long id) {
        return new Count(exams.publish(id).size());
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("hasRole('OWNER')")
    public ExamView unpublish(@PathVariable Long id) {
        exams.unpublish(id);
        return ExamView.of(exams.get(id));
    }

    @GetMapping("/{id}/results")
    @Transactional(readOnly = true)
    public List<ResultView> results(@PathVariable Long id) {
        exams.get(id);
        return exams.results(id).stream().map(ResultView::of).toList();
    }

    @GetMapping("/{id}/report-card/{studentId}")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> reportCard(@PathVariable Long id, @PathVariable Long studentId) {
        return ApiFiles.pdf(reportCards.generate(id, studentId), "report-card-" + id + "-" + studentId + ".pdf");
    }

    private static void requireDates(ExamForm form) {
        if (form.getStartDate() != null && form.getEndDate() != null && form.getEndDate().isBefore(form.getStartDate())) {
            throw new BusinessException("End date must be on or after the start date.");
        }
    }
}
