package com.school.service;

import com.school.repository.BulkSaveRepository;
import com.school.email.EmailEvents;
import com.school.dto.AttendanceReportRow;
import com.school.dto.AttendanceSheetForm;
import com.school.dto.AttendanceSummary;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.StudentAttendance;
import com.school.entity.User;
import com.school.entity.enums.AttendanceStatus;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.SectionRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import com.school.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Daily student attendance sheets, monthly section reports and per-student history. */
@Service
public class StudentAttendanceService {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final BulkSaveRepository bulkSave;
    private final LeaveService leaveService;
    private final StudentAttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final SectionRepository sectionRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final EmailEvents emailEvents;

    public StudentAttendanceService(StudentAttendanceRepository attendanceRepository, StudentRepository studentRepository,
                                    SectionRepository sectionRepository, CurrentUserService currentUserService,
                                    NotificationService notificationService, AuditService auditService, EmailEvents emailEvents,
                                    BulkSaveRepository bulkSave, LeaveService leaveService) {
        this.leaveService = leaveService;
        this.bulkSave = bulkSave;
        this.emailEvents = emailEvents;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Section getSection(Long sectionId) {
        return sectionRepository.findWithDetailsById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section", sectionId));
    }

    /** Sheet of the active students of a section for a date; existing marks prefilled, others default to PRESENT, or LEAVE when it was approved. */
    @Transactional(readOnly = true)
    public AttendanceSheetForm sheet(Long sectionId, LocalDate date) {
        getSection(sectionId);
        List<Student> students = studentRepository.findActiveBySection(sectionId);
        Map<Long, StudentAttendance> existing = existingFor(students, date);
        java.util.Set<Long> onLeave = leaveService.studentsOnLeave(students.stream().map(Student::getId).toList(), date);
        AttendanceSheetForm form = new AttendanceSheetForm();
        form.setSectionId(sectionId);
        form.setDate(date);
        for (Student s : students) {
            StudentAttendance a = existing.get(s.getId());
            AttendanceSheetForm.Row row = new AttendanceSheetForm.Row(s.getId(),
                    a != null ? a.getStatus() : onLeave.contains(s.getId()) ? AttendanceStatus.LEAVE : AttendanceStatus.PRESENT, a != null ? a.getRemarks() : null);
            row.setStudentName(s.getFullName());
            row.setAdmissionNo(s.getAdmissionNo());
            row.setRollNumber(s.getRollNumber());
            form.getRows().add(row);
        }
        return form;
    }

    /** True when at least one student of the section already has attendance for the date. */
    @Transactional(readOnly = true)
    public boolean isMarked(Long sectionId, LocalDate date) {
        List<Student> students = studentRepository.findActiveBySection(sectionId);
        return !existingFor(students, date).isEmpty();
    }

    /**
     * Saves (inserts or updates) the whole sheet in one transaction.
     * @return number of rows saved
     */
    @Transactional
    public int saveSheet(AttendanceSheetForm form) {
        if (form.getSectionId() == null || form.getDate() == null) {
            throw new BusinessException("Select a section and a date.");
        }
        LocalDate date = form.getDate();
        if (date.isAfter(LocalDate.now())) {
            throw new BusinessException("Attendance cannot be marked for a future date.");
        }
        Section section = getSection(form.getSectionId());
        if (form.getRows() == null || form.getRows().isEmpty()) {
            throw new BusinessException("There are no students to mark in " + section.getDisplayName() + ".");
        }
        Map<Long, Student> students = studentRepository.findActiveBySection(section.getId()).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        for (AttendanceSheetForm.Row row : form.getRows()) {
            if (row.getStudentId() == null || !students.containsKey(row.getStudentId())) {
                throw new BusinessException("The sheet contains a student who is not enrolled in "
                        + section.getDisplayName() + ". Reload the sheet and try again.");
            }
            if (row.getStatus() == null) {
                throw new BusinessException("Choose a status for every student.");
            }
        }

        Map<Long, StudentAttendance> existing = existingFor(students.values(), date);
        User markedBy = currentUserService.currentUserReference();
        List<StudentAttendance> toSave = new ArrayList<>();
        List<Student> newlyAbsent = new ArrayList<>();
        for (AttendanceSheetForm.Row row : form.getRows()) {
            Student student = students.get(row.getStudentId());
            StudentAttendance a = existing.get(student.getId());
            AttendanceStatus previous = null;
            if (a == null) {
                a = new StudentAttendance();
                a.setStudent(student);
                a.setAttendanceDate(date);
                existing.put(student.getId(), a);
            } else {
                previous = a.getStatus();
            }
            a.setStatus(row.getStatus());
            a.setRemarks(StringUtils.hasText(row.getRemarks()) ? row.getRemarks().trim() : null);
            a.setMarkedBy(markedBy);
            toSave.add(a);
            if (row.getStatus() == AttendanceStatus.ABSENT && previous != AttendanceStatus.ABSENT) {
                newlyAbsent.add(student);
            }
        }
        bulkSave.saveStudentAttendance(toSave);

        for (Student s : newlyAbsent) {
            emailEvents.studentAbsent(s, date);
            if (s.getParent() != null && s.getParent().getUser() != null) {
                notificationService.notify(s.getParent().getUser(), "Absence: " + s.getFullName(),
                        s.getFullName() + " was marked absent on " + date.format(DISPLAY) + ".", "/portal/attendance");
            }
        }
        auditService.log("SAVE", "StudentAttendance", section.getId(), "Attendance of " + section.getDisplayName()
                + " for " + date + ": " + toSave.size() + " students, " + countStatus(toSave, AttendanceStatus.ABSENT)
                + " absent");
        return toSave.size();
    }

    /** Monthly report of a section: one row per active student with counts per status and percentage. */
    @Transactional(readOnly = true)
    public List<AttendanceReportRow> monthlyReport(Long sectionId, YearMonth month) {
        getSection(sectionId);
        List<Student> students = studentRepository.findActiveBySection(sectionId);
        Map<Long, AttendanceSummary> summaries = new HashMap<>();
        for (Object[] r : attendanceRepository.countByStatusForSection(sectionId, month.atDay(1), month.atEndOfMonth())) {
            summaries.computeIfAbsent((Long) r[0], k -> new AttendanceSummary())
                    .add((AttendanceStatus) r[1], ((Number) r[2]).longValue());
        }
        List<AttendanceReportRow> rows = new ArrayList<>();
        for (Student s : students) {
            rows.add(new AttendanceReportRow(s, summaries.getOrDefault(s.getId(), new AttendanceSummary())));
        }
        return rows;
    }

    /** Excel headers matching {@link #monthlyReportRows(List)}. */
    public List<String> monthlyReportHeaders() {
        return List.of("Roll No", "Admission No", "Student", "Present", "Absent", "Late", "Half day", "Leave",
                "Days marked", "Attendance %");
    }

    public List<List<Object>> monthlyReportRows(List<AttendanceReportRow> report) {
        List<List<Object>> rows = new ArrayList<>();
        for (AttendanceReportRow r : report) {
            AttendanceSummary s = r.getSummary();
            List<Object> row = new ArrayList<>();
            row.add(r.getStudent().getRollNumber());
            row.add(r.getStudent().getAdmissionNo());
            row.add(r.getStudent().getFullName());
            row.add(s.getPresent());
            row.add(s.getAbsent());
            row.add(s.getLate());
            row.add(s.getHalfDay());
            row.add(s.getLeave());
            row.add(s.getTotal());
            row.add(s.getPercent());
            rows.add(row);
        }
        return rows;
    }

    /** Attendance records of a student between two dates (inclusive), oldest first. */
    @Transactional(readOnly = true)
    public List<StudentAttendance> history(Long studentId, LocalDate from, LocalDate to) {
        validateRange(from, to);
        return attendanceRepository.findByStudentAndRange(studentId, from, to);
    }

    /** Counts per status and attendance percentage of a student between two dates (inclusive). */
    @Transactional(readOnly = true)
    public AttendanceSummary summary(Long studentId, LocalDate from, LocalDate to) {
        validateRange(from, to);
        Map<AttendanceStatus, Long> counts = new EnumMap<>(AttendanceStatus.class);
        for (Object[] r : attendanceRepository.countByStatusForStudent(studentId, from, to)) {
            counts.merge((AttendanceStatus) r[0], ((Number) r[1]).longValue(), Long::sum);
        }
        return AttendanceSummary.of(counts);
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BusinessException("Select a date range.");
        }
        if (to.isBefore(from)) {
            throw new BusinessException("The end date must be on or after the start date.");
        }
    }

    private Map<Long, StudentAttendance> existingFor(java.util.Collection<Student> students, LocalDate date) {
        if (students.isEmpty()) {
            return new HashMap<>();
        }
        List<Long> ids = students.stream().map(Student::getId).toList();
        Map<Long, StudentAttendance> map = new HashMap<>();
        for (StudentAttendance a : attendanceRepository.findByDateAndStudentIds(date, ids)) {
            map.put(a.getStudent().getId(), a);
        }
        return map;
    }

    private static long countStatus(List<StudentAttendance> list, AttendanceStatus status) {
        return list.stream().filter(a -> a.getStatus() == status).count();
    }
}
