package com.school.controller;

import com.school.dto.TeacherAttendanceReportRow;
import com.school.dto.TeacherAttendanceSheetForm;
import com.school.entity.enums.AttendanceStatus;
import com.school.service.TeacherAttendanceService;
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
import java.util.ArrayList;
import java.util.List;

/** Staff attendance: daily sheet and monthly report. */
@Controller
@RequestMapping("/attendance/teachers")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
public class TeacherAttendanceController {

    private final TeacherAttendanceService attendanceService;

    public TeacherAttendanceController(TeacherAttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping
    public String sheet(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        model.addAttribute("sheetForm", attendanceService.loadSheet(day));
        model.addAttribute("alreadyMarked", attendanceService.isMarked(day));
        return sheetView(model);
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("sheetForm") TeacherAttendanceSheetForm form, BindingResult result,
                       Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            attendanceService.attachNames(form);
            model.addAttribute("alreadyMarked", form.getDate() != null && attendanceService.isMarked(form.getDate()));
            return sheetView(model);
        }
        int count = attendanceService.saveSheet(form);
        redirect.addFlashAttribute("successMessage", "Attendance saved for " + count + " teachers on " + form.getDate() + ".");
        return "redirect:/attendance/teachers?date=" + form.getDate();
    }

    @GetMapping("/report")
    public String report(@RequestParam(required = false) String month, Model model) {
        YearMonth ym = TeacherAttendanceService.parseMonth(month);
        model.addAttribute("month", ym.toString());
        model.addAttribute("rows", attendanceService.monthlyReport(ym.toString()));
        return "attendance/teacher-report";
    }

    @GetMapping("/report/export")
    public void export(@RequestParam(required = false) String month, HttpServletResponse response) throws IOException {
        YearMonth ym = TeacherAttendanceService.parseMonth(month);
        List<List<Object>> rows = new ArrayList<>();
        for (TeacherAttendanceReportRow r : attendanceService.monthlyReport(ym.toString())) {
            List<Object> row = new ArrayList<>();
            row.add(r.getEmployeeCode());
            row.add(r.getTeacherName());
            row.add(r.getPresent());
            row.add(r.getAbsent());
            row.add(r.getLate());
            row.add(r.getHalfDay());
            row.add(r.getLeave());
            row.add(r.getTotal());
            row.add(r.getAttendancePercent() == null ? "" : r.getAttendancePercent() + "%");
            rows.add(row);
        }
        ExcelExporter.writeToResponse(response, "staff-attendance-" + ym + ".xlsx", "Staff attendance " + ym,
                List.of("Code", "Teacher", "Present", "Absent", "Late", "Half day", "Leave", "Marked days", "Attendance %"),
                rows);
    }

    private String sheetView(Model model) {
        model.addAttribute("statuses", AttendanceStatus.values());
        model.addAttribute("today", LocalDate.now());
        return "attendance/teacher-sheet";
    }
}
