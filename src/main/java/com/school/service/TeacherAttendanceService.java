package com.school.service;

import com.school.repository.BulkSaveRepository;
import com.school.dto.TeacherAttendanceReportRow;
import com.school.dto.TeacherAttendanceSheetForm;
import com.school.entity.Teacher;
import com.school.entity.TeacherAttendance;
import com.school.entity.enums.AttendanceStatus;
import com.school.exception.BusinessException;
import com.school.repository.TeacherAttendanceRepository;
import com.school.repository.TeacherRepository;
import com.school.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Daily staff (teacher) attendance sheet and the monthly summary report. */
@Service
public class TeacherAttendanceService {

    private final BulkSaveRepository bulkSave;
    private final TeacherRepository teacherRepository;
    private final TeacherAttendanceRepository attendanceRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public TeacherAttendanceService(TeacherRepository teacherRepository, TeacherAttendanceRepository attendanceRepository,
                                    CurrentUserService currentUserService, AuditService auditService,
                                    BulkSaveRepository bulkSave) {
        this.bulkSave = bulkSave;
        this.teacherRepository = teacherRepository;
        this.attendanceRepository = attendanceRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    /** All active teachers with the status already marked for the date (unmarked rows have a null status). */
    @Transactional(readOnly = true)
    public TeacherAttendanceSheetForm loadSheet(LocalDate date) {
        rejectFuture(date);
        Map<Long, TeacherAttendance> existing = attendanceRepository.findByDateWithTeacher(date).stream()
                .collect(Collectors.toMap(a -> a.getTeacher().getId(), Function.identity()));
        TeacherAttendanceSheetForm form = new TeacherAttendanceSheetForm();
        form.setDate(date);
        for (Teacher t : teacherRepository.findAllActive()) {
            TeacherAttendanceSheetForm.Row row = new TeacherAttendanceSheetForm.Row();
            row.setTeacherId(t.getId());
            row.setTeacherName(t.getEmployee().getFullName());
            row.setEmployeeCode(t.getEmployee().getEmployeeCode());
            TeacherAttendance a = existing.get(t.getId());
            if (a != null) {
                row.setStatus(a.getStatus());
                row.setCheckIn(a.getCheckIn());
                row.setCheckOut(a.getCheckOut());
                row.setRemarks(a.getRemarks());
            }
            form.getRows().add(row);
        }
        return form;
    }

    /** True when at least one entry exists for the date (the sheet is then an update). */
    @Transactional(readOnly = true)
    public boolean isMarked(LocalDate date) {
        return !attendanceRepository.findByAttendanceDate(date).isEmpty();
    }

    /** Re-fills the display-only names after a validation error. */
    @Transactional(readOnly = true)
    public void attachNames(TeacherAttendanceSheetForm form) {
        Map<Long, Teacher> teachers = teacherRepository.findAllActive().stream()
                .collect(Collectors.toMap(Teacher::getId, Function.identity()));
        for (TeacherAttendanceSheetForm.Row row : form.getRows()) {
            Teacher t = row.getTeacherId() == null ? null : teachers.get(row.getTeacherId());
            row.setTeacherName(t != null ? t.getEmployee().getFullName() : "Unknown");
            row.setEmployeeCode(t != null ? t.getEmployee().getEmployeeCode() : "");
        }
    }

    /** Saves the whole sheet in one transaction (insert or update per teacher and date). */
    @Transactional
    public int saveSheet(TeacherAttendanceSheetForm form) {
        LocalDate date = form.getDate();
        if (date == null) {
            throw new BusinessException("Attendance date is required.");
        }
        rejectFuture(date);
        if (form.getRows() == null || form.getRows().isEmpty()) {
            throw new BusinessException("There are no teachers to mark.");
        }
        Map<Long, Teacher> teachers = teacherRepository.findAllActive().stream()
                .collect(Collectors.toMap(Teacher::getId, Function.identity()));
        Map<Long, TeacherAttendance> existing = attendanceRepository.findByDateWithTeacher(date).stream()
                .collect(Collectors.toMap(a -> a.getTeacher().getId(), Function.identity()));
        Set<Long> seen = new HashSet<>();
        List<TeacherAttendance> toSave = new ArrayList<>();
        for (TeacherAttendanceSheetForm.Row row : form.getRows()) {
            Teacher teacher = teachers.get(row.getTeacherId());
            if (teacher == null) {
                throw new BusinessException("Teacher #" + row.getTeacherId() + " is not an active teacher.");
            }
            if (!seen.add(teacher.getId())) {
                throw new BusinessException("Teacher " + teacher.getFullName() + " appears twice on the sheet.");
            }
            if (row.getStatus() == null) {
                throw new BusinessException("Select a status for " + teacher.getFullName() + ".");
            }
            boolean away = row.getStatus() == AttendanceStatus.ABSENT || row.getStatus() == AttendanceStatus.LEAVE;
            if (!away && row.getCheckIn() != null && row.getCheckOut() != null
                    && row.getCheckOut().isBefore(row.getCheckIn())) {
                throw new BusinessException("Check-out is before check-in for " + teacher.getFullName() + ".");
            }
            TeacherAttendance a = existing.get(teacher.getId());
            if (a == null) {
                a = new TeacherAttendance();
                a.setTeacher(teacher);
                a.setAttendanceDate(date);
            }
            a.setStatus(row.getStatus());
            a.setCheckIn(away ? null : row.getCheckIn());
            a.setCheckOut(away ? null : row.getCheckOut());
            a.setRemarks(StringUtils.hasText(row.getRemarks()) ? row.getRemarks().trim() : null);
            a.setMarkedBy(currentUserService.currentUserReference());
            toSave.add(a);
        }
        bulkSave.saveTeacherAttendance(toSave);
        attendanceRepository.flush();
        auditService.log(existing.isEmpty() ? "CREATE" : "UPDATE", "TeacherAttendance", null,
                "Staff attendance for " + date + ": " + toSave.size() + " teachers");
        return toSave.size();
    }

    /** Per-teacher status counts for a yyyy-MM month (active teachers plus anyone with entries in that month). */
    @Transactional(readOnly = true)
    public List<TeacherAttendanceReportRow> monthlyReport(String month) {
        YearMonth ym = parseMonth(month);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        Map<Long, TeacherAttendanceReportRow> rows = new LinkedHashMap<>();
        for (Teacher t : teacherRepository.findAllActive()) {
            rows.put(t.getId(), new TeacherAttendanceReportRow(t.getId(), t.getEmployee().getEmployeeCode(),
                    t.getEmployee().getFullName()));
        }
        for (Object[] r : attendanceRepository.countByTeacherAndStatus(from, to)) {
            Long teacherId = (Long) r[0];
            TeacherAttendanceReportRow row = rows.get(teacherId);
            if (row == null) {
                Teacher t = teacherRepository.findWithEmployeeById(teacherId).orElse(null);
                if (t == null) {
                    continue;
                }
                row = new TeacherAttendanceReportRow(t.getId(), t.getEmployee().getEmployeeCode(),
                        t.getEmployee().getFullName());
                rows.put(teacherId, row);
            }
            row.add((AttendanceStatus) r[1], ((Number) r[2]).longValue());
        }
        return new ArrayList<>(rows.values());
    }

    public static YearMonth parseMonth(String month) {
        if (!StringUtils.hasText(month)) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException("Month must be in yyyy-MM format.");
        }
    }

    private static void rejectFuture(LocalDate date) {
        if (date != null && date.isAfter(LocalDate.now())) {
            throw new BusinessException("Attendance cannot be marked for a future date.");
        }
    }
}
