package com.school.service;

import com.school.entity.Notification;
import com.school.repository.BulkSaveRepository;
import com.school.email.EmailEvents;
import com.school.dto.AttendanceSummary;
import com.school.dto.ExamForm;
import com.school.dto.MarksEntryForm;
import com.school.dto.ReportCard;
import com.school.dto.SubjectMarksStatus;
import com.school.entity.AcademicYear;
import com.school.entity.Exam;
import com.school.entity.Mark;
import com.school.entity.Result;
import com.school.entity.SchoolClass;
import com.school.entity.Student;
import com.school.entity.Subject;
import com.school.entity.enums.ResultStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.ExamRepository;
import com.school.repository.MarkRepository;
import com.school.repository.ResultRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.StudentRepository;
import com.school.repository.SubjectRepository;
import com.school.utility.GradeCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Examinations: scheduling, marks entry, result publication, ranks and report cards. */
@Service
public class ExamService {

    public static final String ABSENT_GRADE = "AB";
    static final List<String> GRADES = List.of("A1", "A2", "B1", "B2", "C1", "C2", "D", "E");

    private final BulkSaveRepository bulkSave;
    private final ExamRepository examRepository;
    private final MarkRepository markRepository;
    private final ResultRepository resultRepository;
    private final SubjectRepository subjectRepository;
    private final StudentRepository studentRepository;
    private final SchoolClassRepository classRepository;
    private final AcademicYearService academicYearService;
    private final StudentAttendanceService attendanceService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final EmailEvents emailEvents;

    public ExamService(ExamRepository examRepository, MarkRepository markRepository, ResultRepository resultRepository,
                       SubjectRepository subjectRepository, StudentRepository studentRepository,
                       SchoolClassRepository classRepository, AcademicYearService academicYearService,
                       StudentAttendanceService attendanceService, NotificationService notificationService,
                       AuditService auditService, EmailEvents emailEvents,
                       BulkSaveRepository bulkSave) {
        this.bulkSave = bulkSave;
        this.emailEvents = emailEvents;
        this.examRepository = examRepository;
        this.markRepository = markRepository;
        this.resultRepository = resultRepository;
        this.subjectRepository = subjectRepository;
        this.studentRepository = studentRepository;
        this.classRepository = classRepository;
        this.academicYearService = academicYearService;
        this.attendanceService = attendanceService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    // ---------- Exams ----------

    @Transactional(readOnly = true)
    public List<Exam> search(Long yearId, Long classId) {
        return examRepository.search(yearId, classId);
    }

    @Transactional(readOnly = true)
    public Exam get(Long id) {
        return examRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Exam", id));
    }

    @Transactional(readOnly = true)
    public ExamForm formFor(Long id) {
        Exam e = get(id);
        ExamForm f = new ExamForm();
        f.setId(e.getId());
        f.setName(e.getName());
        f.setExamType(e.getExamType());
        f.setAcademicYearId(e.getAcademicYear().getId());
        f.setClassId(e.getSchoolClass().getId());
        f.setStartDate(e.getStartDate());
        f.setEndDate(e.getEndDate());
        return f;
    }

    @Transactional(readOnly = true)
    public ExamForm newForm() {
        ExamForm f = new ExamForm();
        academicYearService.findCurrent().ifPresent(y -> f.setAcademicYearId(y.getId()));
        return f;
    }

    @Transactional
    public Exam create(ExamForm form) {
        validate(form, null);
        Exam exam = new Exam();
        apply(form, exam);
        Exam saved = examRepository.save(exam);
        emailEvents.examScheduled(saved, studentRepository.findActiveByClass(saved.getSchoolClass().getId()));
        auditService.log("CREATE", "Exam", saved.getId(), saved.getName() + " for " + saved.getSchoolClass().getName());
        return saved;
    }

    @Transactional
    public Exam update(Long id, ExamForm form) {
        Exam exam = get(id);
        if (exam.isPublished()) {
            throw new BusinessException("Results of this exam are published. Unpublish them before editing the exam.");
        }
        if (!Objects.equals(exam.getSchoolClass().getId(), form.getClassId())
                && !markRepository.findByExam(id).isEmpty()) {
            throw new BusinessException("Marks have already been entered; the class of this exam cannot be changed.");
        }
        validate(form, id);
        apply(form, exam);
        auditService.log("UPDATE", "Exam", id, "Updated " + exam.getName());
        return exam;
    }

    @Transactional
    public void delete(Long id) {
        Exam exam = get(id);
        if (exam.isPublished()) {
            throw new BusinessException("A published exam cannot be deleted. Unpublish the results first.");
        }
        resultRepository.deleteByExamId(id);
        int marks = markRepository.deleteByExamId(id);
        examRepository.delete(exam);
        examRepository.flush();
        auditService.log("DELETE", "Exam", id, "Deleted " + exam.getName() + " (" + marks + " marks removed)");
    }

    private void validate(ExamForm form, Long id) {
        if (form.getStartDate() != null && form.getEndDate() != null && form.getEndDate().isBefore(form.getStartDate())) {
            throw new BusinessException("The end date must be on or after the start date.");
        }
        String name = form.getName() == null ? "" : form.getName().trim();
        boolean dup = id == null
                ? examRepository.existsByNameIgnoreCaseAndAcademicYearIdAndSchoolClassId(name,
                        form.getAcademicYearId(), form.getClassId())
                : examRepository.existsByNameIgnoreCaseAndAcademicYearIdAndSchoolClassIdAndIdNot(name,
                        form.getAcademicYearId(), form.getClassId(), id);
        if (dup) {
            throw new DuplicateResourceException("An exam named \"" + name + "\" already exists for this class and year.");
        }
    }

    private void apply(ExamForm form, Exam exam) {
        AcademicYear year = academicYearService.get(form.getAcademicYearId());
        SchoolClass schoolClass = classRepository.findById(form.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class", form.getClassId()));
        exam.setName(form.getName().trim());
        exam.setExamType(form.getExamType());
        exam.setAcademicYear(year);
        exam.setSchoolClass(schoolClass);
        exam.setStartDate(form.getStartDate());
        exam.setEndDate(form.getEndDate());
    }

    // ---------- Marks entry ----------

    @Transactional(readOnly = true)
    public List<Subject> subjectsOf(Exam exam) {
        return subjectRepository.findByClassId(exam.getSchoolClass().getId());
    }

    @Transactional(readOnly = true)
    public Subject subjectOf(Exam exam, Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject", subjectId));
        if (!Objects.equals(subject.getSchoolClass().getId(), exam.getSchoolClass().getId())) {
            throw new BusinessException("Subject " + subject.getName() + " is not taught in "
                    + exam.getSchoolClass().getName() + ".");
        }
        return subject;
    }

    /** Marks-entry progress per subject of the exam's class. */
    @Transactional(readOnly = true)
    public List<SubjectMarksStatus> marksStatus(Long examId) {
        Exam exam = get(examId);
        long students = studentRepository.findActiveByClass(exam.getSchoolClass().getId()).size();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] r : markRepository.countBySubject(examId)) {
            counts.put((Long) r[0], ((Number) r[1]).longValue());
        }
        List<SubjectMarksStatus> list = new ArrayList<>();
        for (Subject s : subjectsOf(exam)) {
            list.add(new SubjectMarksStatus(s, counts.getOrDefault(s.getId(), 0L), students));
        }
        return list;
    }

    /** Marks sheet of one subject for every active student of the exam's class, prefilled with saved marks. */
    @Transactional(readOnly = true)
    public MarksEntryForm marksSheet(Long examId, Long subjectId) {
        Exam exam = get(examId);
        subjectOf(exam, subjectId);
        Map<Long, Mark> existing = markRepository.findByExamAndSubject(examId, subjectId).stream()
                .collect(Collectors.toMap(m -> m.getStudent().getId(), Function.identity(), (a, b) -> a));
        MarksEntryForm form = new MarksEntryForm();
        form.setExamId(examId);
        form.setSubjectId(subjectId);
        for (Student s : studentRepository.findActiveByClass(exam.getSchoolClass().getId())) {
            Mark m = existing.get(s.getId());
            MarksEntryForm.Row row = m == null ? new MarksEntryForm.Row(s.getId(), null, false, null)
                    : new MarksEntryForm.Row(s.getId(), m.getMarksObtained(), m.isAbsent(), m.getRemarks());
            row.setStudentName(s.getFullName());
            row.setAdmissionNo(s.getAdmissionNo());
            row.setRollNumber(s.getRollNumber());
            row.setSectionName(s.getSection().getName());
            row.setGrade(m == null ? null : m.getGrade());
            form.getRows().add(row);
        }
        return form;
    }

    /**
     * Saves marks of one subject. Rows with neither marks nor absent flag are skipped (or cleared if saved before).
     * @return number of marks saved
     */
    @Transactional
    public int saveMarks(MarksEntryForm form) {
        Exam exam = get(form.getExamId());
        if (exam.isPublished()) {
            throw new BusinessException("Results of " + exam.getName() + " are published; marks can no longer be changed.");
        }
        Subject subject = subjectOf(exam, form.getSubjectId());
        Map<Long, Student> students = studentRepository.findActiveByClass(exam.getSchoolClass().getId()).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<Long, Mark> existing = markRepository.findByExamAndSubject(exam.getId(), subject.getId()).stream()
                .collect(Collectors.toMap(m -> m.getStudent().getId(), Function.identity(), (a, b) -> a));
        BigDecimal max = subject.getMaxMarks();

        List<Mark> toSave = new ArrayList<>();
        List<Mark> toDelete = new ArrayList<>();
        for (MarksEntryForm.Row row : form.getRows()) {
            Student student = row.getStudentId() == null ? null : students.get(row.getStudentId());
            if (student == null) {
                throw new BusinessException("The sheet contains a student who is not enrolled in "
                        + exam.getSchoolClass().getName() + ". Reload the sheet and try again.");
            }
            BigDecimal obtained = row.isAbsent() ? null : row.getMarksObtained();
            Mark mark = existing.get(student.getId());
            if (!row.isAbsent() && obtained == null) {
                if (mark != null) {
                    toDelete.add(mark);
                }
                continue;
            }
            if (obtained != null && (obtained.signum() < 0 || obtained.compareTo(max) > 0)) {
                throw new BusinessException("Marks of " + student.getFullName() + " must be between 0 and "
                        + max.stripTrailingZeros().toPlainString() + ".");
            }
            if (mark == null) {
                mark = new Mark();
                mark.setExam(exam);
                mark.setStudent(student);
                mark.setSubject(subject);
            }
            mark.setAbsent(row.isAbsent());
            mark.setMarksObtained(obtained);
            mark.setMaxMarks(max);
            mark.setGrade(row.isAbsent() ? ABSENT_GRADE : GradeCalculator.grade(GradeCalculator.percentage(obtained, max)));
            mark.setRemarks(StringUtils.hasText(row.getRemarks()) ? row.getRemarks().trim() : null);
            toSave.add(mark);
        }
        markRepository.deleteAll(toDelete);
        bulkSave.saveMarks(toSave);
        auditService.log("SAVE", "Mark", exam.getId(), "Marks of " + subject.getName() + " in " + exam.getName()
                + " for " + exam.getSchoolClass().getName() + ": " + toSave.size() + " students");
        return toSave.size();
    }

    // ---------- Results ----------

    /** Computes totals, grades, pass/fail and dense ranks, replaces the result rows and publishes the exam. */
    @Transactional
    public List<Result> publish(Long examId) {
        Exam exam = get(examId);
        if (exam.isPublished()) {
            throw new BusinessException("Results of " + exam.getName() + " are already published.");
        }
        List<Subject> subjects = subjectsOf(exam);
        if (subjects.isEmpty()) {
            throw new BusinessException("No subjects are configured for " + exam.getSchoolClass().getName() + ".");
        }
        List<Student> students = studentRepository.findActiveByClass(exam.getSchoolClass().getId());
        if (students.isEmpty()) {
            throw new BusinessException("There are no active students in " + exam.getSchoolClass().getName() + ".");
        }
        Map<Long, Map<Long, Mark>> marksByStudent = new HashMap<>();
        for (Mark m : markRepository.findByExam(examId)) {
            marksByStudent.computeIfAbsent(m.getStudent().getId(), k -> new HashMap<>()).put(m.getSubject().getId(), m);
        }
        List<String> missing = new ArrayList<>();
        for (Subject sub : subjects) {
            long count = students.stream()
                    .filter(s -> marksByStudent.getOrDefault(s.getId(), Map.of()).containsKey(sub.getId())).count();
            if (count < students.size()) {
                missing.add(sub.getName() + " (" + (students.size() - count) + " pending)");
            }
        }
        if (!missing.isEmpty()) {
            throw new BusinessException("Marks entry is incomplete: " + String.join(", ", missing) + ".");
        }

        List<Result> results = new ArrayList<>();
        for (Student s : students) {
            results.add(computeResult(exam, s, subjects, marksByStudent.get(s.getId())));
        }
        assignDenseRanks(results);

        resultRepository.deleteByExamId(examId);
        resultRepository.saveAll(results);
        exam.setPublished(true);

        for (Result r : results) {
            emailEvents.reportCardPublished(exam, r.getStudent(), r);
        }
        List<Notification> notifications = new ArrayList<>();
        for (Student s : students) {
            String msg = "Results of " + exam.getName() + " are published. View your report card in the portal.";
            if (s.getUser() != null) {
                notifications.add(notificationService.create(s.getUser(), "Results published: " + exam.getName(), msg,
                        "/portal/results"));
            }
            if (s.getParent() != null && s.getParent().getUser() != null) {
                notifications.add(notificationService.create(s.getParent().getUser(), "Results published: " + exam.getName(),
                        "Results of " + s.getFullName() + " for " + exam.getName() + " are published.", "/portal/results"));
            }
        }
        bulkSave.saveNotifications(notifications);
        auditService.log("PUBLISH", "Exam", examId, "Published results of " + exam.getName() + " for "
                + exam.getSchoolClass().getName() + " (" + results.size() + " students)");
        return results;
    }

    /** Reverts publication so that marks can be corrected; the result rows are removed. */
    @Transactional
    public void unpublish(Long examId) {
        Exam exam = get(examId);
        if (!exam.isPublished()) {
            throw new BusinessException("Results of " + exam.getName() + " are not published.");
        }
        resultRepository.deleteByExamId(examId);
        exam.setPublished(false);
        auditService.log("UNPUBLISH", "Exam", examId, "Unpublished results of " + exam.getName());
    }

    static Result computeResult(Exam exam, Student student, List<Subject> subjects, Map<Long, Mark> marks) {
        BigDecimal obtained = BigDecimal.ZERO;
        BigDecimal max = BigDecimal.ZERO;
        boolean fail = false;
        for (Subject sub : subjects) {
            Mark m = marks == null ? null : marks.get(sub.getId());
            BigDecimal subjectMax = m != null && m.getMaxMarks() != null ? m.getMaxMarks() : sub.getMaxMarks();
            max = max.add(subjectMax);
            if (m == null || m.isAbsent() || m.getMarksObtained() == null) {
                fail = true;
                continue;
            }
            obtained = obtained.add(m.getMarksObtained());
            if (m.getMarksObtained().compareTo(sub.getPassMarks()) < 0) {
                fail = true;
            }
        }
        Result r = new Result();
        r.setExam(exam);
        r.setStudent(student);
        r.setTotalObtained(obtained);
        r.setTotalMax(max);
        BigDecimal pct = GradeCalculator.percentage(obtained, max);
        r.setPercentage(pct);
        r.setGrade(GradeCalculator.grade(pct));
        r.setStatus(fail ? ResultStatus.FAIL : ResultStatus.PASS);
        return r;
    }

    /** Dense rank by percentage, highest first; equal percentages share a rank (1, 2, 2, 3). */
    static void assignDenseRanks(List<Result> results) {
        results.sort(Comparator.comparing(Result::getPercentage).reversed());
        int rank = 0;
        BigDecimal previous = null;
        for (Result r : results) {
            if (previous == null || r.getPercentage().compareTo(previous) != 0) {
                rank++;
                previous = r.getPercentage();
            }
            r.setClassRank(rank);
        }
    }

    @Transactional(readOnly = true)
    public List<Result> results(Long examId) {
        return resultRepository.findByExamWithDetails(examId);
    }

    /** Grade label to number of students, in grade order (for the distribution chart). */
    public Map<String, Long> gradeDistribution(List<Result> results) {
        Map<String, Long> dist = new LinkedHashMap<>();
        GRADES.forEach(g -> dist.put(g, 0L));
        for (Result r : results) {
            if (r.getGrade() != null) {
                dist.merge(r.getGrade(), 1L, Long::sum);
            }
        }
        return dist;
    }

    public List<String> resultHeaders() {
        return List.of("Rank", "Admission No", "Student", "Section", "Roll No", "Total", "Max", "Percentage", "Grade",
                "Result");
    }

    public List<List<Object>> resultRows(List<Result> results) {
        List<List<Object>> rows = new ArrayList<>();
        for (Result r : results) {
            List<Object> row = new ArrayList<>();
            row.add(r.getClassRank());
            row.add(r.getStudent().getAdmissionNo());
            row.add(r.getStudent().getFullName());
            row.add(r.getStudent().getSection().getDisplayName());
            row.add(r.getStudent().getRollNumber());
            row.add(r.getTotalObtained());
            row.add(r.getTotalMax());
            row.add(r.getPercentage());
            row.add(r.getGrade());
            row.add(r.getStatus().name());
            rows.add(row);
        }
        return rows;
    }

    // ---------- Portal ----------

    /** Results of published exams of a student, newest first. */
    @Transactional(readOnly = true)
    public List<Result> publishedResultsOfStudent(Long studentId) {
        return resultRepository.findPublishedByStudent(studentId);
    }

    /** Report card of a student for a published exam. */
    @Transactional(readOnly = true)
    public ReportCard reportCard(Long examId, Long studentId) {
        Exam exam = get(examId);
        if (!exam.isPublished()) {
            throw new BusinessException("Results of " + exam.getName() + " are not published yet.");
        }
        Student student = studentRepository.findWithDetailsById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        Result result = resultRepository.findByExamIdAndStudentId(examId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("No result of " + student.getFullName()
                        + " for " + exam.getName()));
        List<Mark> marks = markRepository.findByExamAndStudent(examId, studentId);
        if (student.getSection().getClassTeacher() != null) {
            student.getSection().getClassTeacher().getFullName(); // initialise for the PDF / views
        }
        AttendanceSummary attendance = null;
        LocalDate from = exam.getAcademicYear().getStartDate();
        LocalDate to = exam.getEndDate().isAfter(LocalDate.now()) ? LocalDate.now() : exam.getEndDate();
        if (from != null && !to.isBefore(from)) {
            attendance = attendanceService.summary(studentId, from, to);
        }
        return new ReportCard(student, exam, marks, result, attendance);
    }
}
