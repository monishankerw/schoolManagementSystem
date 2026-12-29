package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Daily attendance sheets and monthly reports of students and teachers. GET a sheet, set each status, PUT it back. */
@RestController
@RequestMapping("/api/attendance")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class AttendanceApiController {

    private final StudentAttendanceService students;
    private final TeacherAttendanceService teachers;

    public AttendanceApiController(StudentAttendanceService students, TeacherAttendanceService teachers) {
        this.students = students;
        this.teachers = teachers;
    }

    @GetMapping("/students")
    @Transactional(readOnly = true)
    public AttendanceSheetForm sheet(@RequestParam Long sectionId, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return students.sheet(sectionId, date == null ? LocalDate.now() : date);
    }

    @PutMapping("/students")
    public Count save(@Valid @RequestBody AttendanceSheetForm sheet) {
        return new Count(students.saveSheet(sheet));
    }

    @GetMapping("/students/report")
    @Transactional(readOnly = true)
    public List<AttendanceReportView> report(@RequestParam Long sectionId, @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return students.monthlyReport(sectionId, month == null ? YearMonth.now() : month).stream().map(AttendanceReportView::of).toList();
    }

    @GetMapping("/teachers")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public TeacherAttendanceSheetForm teacherSheet(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return teachers.loadSheet(date == null ? LocalDate.now() : date);
    }

    @PutMapping("/teachers")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public Count saveTeachers(@Valid @RequestBody TeacherAttendanceSheetForm sheet) {
        return new Count(teachers.saveSheet(sheet));
    }

    @GetMapping("/teachers/report")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public List<TeacherAttendanceReportRow> teacherReport(@RequestParam(required = false) String month) {
        return teachers.monthlyReport(TeacherAttendanceService.parseMonth(month).toString());
    }
}
