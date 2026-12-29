package com.school.controller;

import com.school.dto.AttendanceReportRow;
import com.school.dto.AttendanceSheetForm;
import com.school.entity.Section;
import com.school.entity.enums.AttendanceStatus;
import com.school.service.AcademicService;
import com.school.service.StudentAttendanceService;
import com.school.utility.ExcelExporter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Controller
@RequestMapping("/attendance/students")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class StudentAttendanceController {

    private final StudentAttendanceService attendanceService;
    private final AcademicService academicService;

    public StudentAttendanceController(StudentAttendanceService attendanceService, AcademicService academicService) {
        this.attendanceService = attendanceService;
        this.academicService = academicService;
    }

    @GetMapping
    public String sheet(@RequestParam(required = false) Long sectionId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        if (sectionId != null) {
            Section section = attendanceService.getSection(sectionId);
            model.addAttribute("section", section);
            model.addAttribute("attendanceSheetForm", attendanceService.sheet(sectionId, day));
            model.addAttribute("alreadyMarked", attendanceService.isMarked(sectionId, day));
        }
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("date", day);
        model.addAttribute("today", LocalDate.now());
        return sheetView(model, sectionId);
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("attendanceSheetForm") AttendanceSheetForm form, BindingResult result,
                       Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            if (form.getSectionId() != null) {
                Section section = attendanceService.getSection(form.getSectionId());
                model.addAttribute("section", section);
                // re-attach display data from the server, never from the posted form
                AttendanceSheetForm fresh = attendanceService.sheet(form.getSectionId(),
                        form.getDate() == null ? LocalDate.now() : form.getDate());
                for (AttendanceSheetForm.Row posted : form.getRows()) {
                    fresh.getRows().stream().filter(r -> r.getStudentId().equals(posted.getStudentId())).findFirst()
                            .ifPresent(r -> {
                                posted.setStudentName(r.getStudentName());
                                posted.setAdmissionNo(r.getAdmissionNo());
                                posted.setRollNumber(r.getRollNumber());
                            });
                }
            }
            model.addAttribute("sectionId", form.getSectionId());
            model.addAttribute("date", form.getDate() == null ? LocalDate.now() : form.getDate());
            model.addAttribute("today", LocalDate.now());
            return sheetView(model, form.getSectionId());
        }
        int saved = attendanceService.saveSheet(form);
        redirect.addFlashAttribute("successMessage", "Attendance saved for " + saved + " students.");
        redirect.addAttribute("sectionId", form.getSectionId());
        redirect.addAttribute("date", form.getDate());
        return "redirect:/attendance/students";
    }

    @GetMapping("/report")
    public String report(@RequestParam(required = false) Long sectionId,
                         @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                         Model model) {
        YearMonth m = month == null ? YearMonth.now() : month;
        if (sectionId != null) {
            model.addAttribute("section", attendanceService.getSection(sectionId));
            model.addAttribute("report", attendanceService.monthlyReport(sectionId, m));
        }
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("month", m);
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("sections", academicService.allSections());
        return "attendance/student-report";
    }

    @GetMapping("/report/export")
    public void export(@RequestParam Long sectionId,
                       @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                       HttpServletResponse response) throws IOException {
        YearMonth m = month == null ? YearMonth.now() : month;
        Section section = attendanceService.getSection(sectionId);
        List<AttendanceReportRow> report = attendanceService.monthlyReport(sectionId, m);
        ExcelExporter.writeToResponse(response, "attendance-" + section.getDisplayName() + "-" + m + ".xlsx",
                "Attendance " + m, attendanceService.monthlyReportHeaders(), attendanceService.monthlyReportRows(report));
    }

    private String sheetView(Model model, Long sectionId) {
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("sections", academicService.allSections());
        model.addAttribute("statuses", AttendanceStatus.values());
        if (sectionId != null && !model.containsAttribute("section")) {
            model.addAttribute("section", attendanceService.getSection(sectionId));
        }
        return "attendance/student-sheet";
    }
}
