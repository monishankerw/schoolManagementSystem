package com.school.service;

import com.school.dto.ExamForm;
import com.school.dto.MarksEntryForm;
import com.school.entity.AcademicYear;
import com.school.entity.Exam;
import com.school.entity.Mark;
import com.school.entity.Result;
import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.Subject;
import com.school.entity.enums.ResultStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.ExamRepository;
import com.school.repository.MarkRepository;
import com.school.repository.ResultRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.StudentRepository;
import com.school.repository.SubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExamServiceTest {

    @Mock
    com.school.email.EmailEvents emailEvents;

    @Mock com.school.repository.BulkSaveRepository bulkSave;
    @Mock ExamRepository examRepository;
    @Mock MarkRepository markRepository;
    @Mock ResultRepository resultRepository;
    @Mock SubjectRepository subjectRepository;
    @Mock StudentRepository studentRepository;
    @Mock SchoolClassRepository classRepository;
    @Mock AcademicYearService academicYearService;
    @Mock StudentAttendanceService attendanceService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;
    @InjectMocks ExamService service;

    private SchoolClass schoolClass;
    private Exam exam;
    private Subject math;
    private Subject english;
    private Student a;
    private Student b;
    private Student c;

    @BeforeEach
    void setUp() {
        schoolClass = new SchoolClass();
        schoolClass.setId(8L);
        schoolClass.setName("Class 8");
        AcademicYear year = new AcademicYear();
        year.setId(1L);
        exam = new Exam();
        exam.setId(100L);
        exam.setName("Half Yearly");
        exam.setSchoolClass(schoolClass);
        exam.setAcademicYear(year);
        exam.setStartDate(LocalDate.of(2026, 9, 21));
        exam.setEndDate(LocalDate.of(2026, 9, 30));
        math = subject(1L, "Mathematics");
        english = subject(2L, "English");
        Section sec = new Section();
        sec.setName("A");
        sec.setSchoolClass(schoolClass);
        a = student(11L, "A", sec);
        b = student(12L, "B", sec);
        c = student(13L, "C", sec);
        when(examRepository.findWithDetailsById(100L)).thenReturn(Optional.of(exam));
        when(subjectRepository.findById(1L)).thenReturn(Optional.of(math));
        when(subjectRepository.findById(2L)).thenReturn(Optional.of(english));
        when(subjectRepository.findByClassId(8L)).thenReturn(List.of(english, math));
        when(studentRepository.findActiveByClass(8L)).thenReturn(List.of(a, b, c));
    }

    private Subject subject(Long id, String name) {
        Subject s = new Subject();
        s.setId(id);
        s.setName(name);
        s.setSchoolClass(schoolClass);
        s.setMaxMarks(new BigDecimal("100"));
        s.setPassMarks(new BigDecimal("33"));
        return s;
    }

    private Student student(Long id, String name, Section sec) {
        Student s = new Student();
        s.setId(id);
        s.setFirstName(name);
        s.setSection(sec);
        return s;
    }

    private Mark mark(Student s, Subject sub, String obtained, boolean absent) {
        Mark m = new Mark();
        m.setExam(exam);
        m.setStudent(s);
        m.setSubject(sub);
        m.setMaxMarks(sub.getMaxMarks());
        m.setAbsent(absent);
        m.setMarksObtained(obtained == null ? null : new BigDecimal(obtained));
        return m;
    }

    @Test
    void resultGradeAndPassForGoodMarks() {
        Result r = ExamService.computeResult(exam, a, List.of(math, english),
                Map.of(1L, mark(a, math, "95", false), 2L, mark(a, english, "89", false)));
        assertThat(r.getTotalObtained()).isEqualByComparingTo("184");
        assertThat(r.getTotalMax()).isEqualByComparingTo("200");
        assertThat(r.getPercentage()).isEqualByComparingTo("92.00");
        assertThat(r.getGrade()).isEqualTo("A1");
        assertThat(r.getStatus()).isEqualTo(ResultStatus.PASS);
    }

    @Test
    void failsWhenAnySubjectBelowPassMarks() {
        Result r = ExamService.computeResult(exam, a, List.of(math, english),
                Map.of(1L, mark(a, math, "32", false), 2L, mark(a, english, "99", false)));
        assertThat(r.getStatus()).isEqualTo(ResultStatus.FAIL);
        assertThat(r.getGrade()).isEqualTo("B2"); // 65.5%
    }

    @Test
    void failsWhenAbsent() {
        Result r = ExamService.computeResult(exam, a, List.of(math, english),
                Map.of(1L, mark(a, math, null, true), 2L, mark(a, english, "99", false)));
        assertThat(r.getStatus()).isEqualTo(ResultStatus.FAIL);
        assertThat(r.getTotalObtained()).isEqualByComparingTo("99");
    }

    @Test
    void denseRankWithTies() {
        List<Result> results = new ArrayList<>();
        for (String p : new String[]{"80", "92", "80", "70"}) {
            Result r = new Result();
            r.setPercentage(new BigDecimal(p));
            results.add(r);
        }
        ExamService.assignDenseRanks(results);
        assertThat(results).extracting(Result::getClassRank).containsExactly(1, 2, 2, 3);
        assertThat(results.get(0).getPercentage()).isEqualByComparingTo("92");
    }

    @Test
    void rejectsMarksAboveMax() {
        MarksEntryForm f = new MarksEntryForm();
        f.setExamId(100L);
        f.setSubjectId(1L);
        f.getRows().add(new MarksEntryForm.Row(11L, new BigDecimal("101"), false, null));
        assertThatThrownBy(() -> service.saveMarks(f)).isInstanceOf(BusinessException.class).hasMessageContaining("between 0 and 100");
        verify(bulkSave, never()).saveMarks(any());
    }

    @Test
    void rejectsStudentOutsideClass() {
        MarksEntryForm f = new MarksEntryForm();
        f.setExamId(100L);
        f.setSubjectId(1L);
        f.getRows().add(new MarksEntryForm.Row(999L, new BigDecimal("50"), false, null));
        assertThatThrownBy(() -> service.saveMarks(f)).isInstanceOf(BusinessException.class).hasMessageContaining("not enrolled");
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveMarksComputesGradeAndClearsMarksForAbsent() {
        MarksEntryForm f = new MarksEntryForm();
        f.setExamId(100L);
        f.setSubjectId(1L);
        f.getRows().add(new MarksEntryForm.Row(11L, new BigDecimal("72"), false, null));
        f.getRows().add(new MarksEntryForm.Row(12L, new BigDecimal("50"), true, null));
        f.getRows().add(new MarksEntryForm.Row(13L, null, false, null));

        assertThat(service.saveMarks(f)).isEqualTo(2);

        ArgumentCaptor<List<Mark>> captor = ArgumentCaptor.forClass(List.class);
        verify(bulkSave).saveMarks(captor.capture());
        List<Mark> saved = captor.getValue();
        assertThat(saved.get(0).getGrade()).isEqualTo("B1");
        assertThat(saved.get(1).isAbsent()).isTrue();
        assertThat(saved.get(1).getMarksObtained()).isNull();
        assertThat(saved.get(1).getGrade()).isEqualTo(ExamService.ABSENT_GRADE);
    }

    @Test
    void publishedExamBlocksMarksEdits() {
        exam.setPublished(true);
        MarksEntryForm f = new MarksEntryForm();
        f.setExamId(100L);
        f.setSubjectId(1L);
        f.getRows().add(new MarksEntryForm.Row(11L, new BigDecimal("50"), false, null));
        assertThatThrownBy(() -> service.saveMarks(f)).isInstanceOf(BusinessException.class).hasMessageContaining("published");
    }

    @Test
    void subjectOfAnotherClassRejected() {
        SchoolClass other = new SchoolClass();
        other.setId(6L);
        other.setName("Class 6");
        math.setSchoolClass(other);
        assertThatThrownBy(() -> service.marksSheet(100L, 1L)).isInstanceOf(BusinessException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishRanksAndMarksExamPublished() {
        when(markRepository.findByExam(100L)).thenReturn(List.of(
                mark(a, math, "90", false), mark(a, english, "90", false),
                mark(b, math, "95", false), mark(b, english, "85", false),
                mark(c, math, "20", false), mark(c, english, "60", false)));

        List<Result> results = service.publish(100L);

        assertThat(exam.isPublished()).isTrue();
        verify(resultRepository).deleteByExamId(100L);
        ArgumentCaptor<List<Result>> captor = ArgumentCaptor.forClass(List.class);
        verify(resultRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
        Result ra = results.stream().filter(r -> r.getStudent() == a).findFirst().orElseThrow();
        Result rb = results.stream().filter(r -> r.getStudent() == b).findFirst().orElseThrow();
        Result rc = results.stream().filter(r -> r.getStudent() == c).findFirst().orElseThrow();
        assertThat(ra.getClassRank()).isEqualTo(1);
        assertThat(rb.getClassRank()).isEqualTo(1);
        assertThat(rc.getClassRank()).isEqualTo(2);
        assertThat(rc.getStatus()).isEqualTo(ResultStatus.FAIL);
    }

    @Test
    void publishRequiresCompleteMarks() {
        when(markRepository.findByExam(100L)).thenReturn(List.of(mark(a, math, "90", false)));
        assertThatThrownBy(() -> service.publish(100L)).isInstanceOf(BusinessException.class).hasMessageContaining("incomplete");
        assertThat(exam.isPublished()).isFalse();
    }

    @Test
    void cannotDeletePublishedExam() {
        exam.setPublished(true);
        assertThatThrownBy(() -> service.delete(100L)).isInstanceOf(BusinessException.class);
        verify(examRepository, never()).delete(any());
    }

    @Test
    void createRejectsEndBeforeStartAndDuplicates() {
        ExamForm f = new ExamForm();
        f.setName("Unit Test 1");
        f.setAcademicYearId(1L);
        f.setClassId(8L);
        f.setStartDate(LocalDate.of(2026, 7, 10));
        f.setEndDate(LocalDate.of(2026, 7, 1));
        assertThatThrownBy(() -> service.create(f)).isInstanceOf(BusinessException.class).hasMessageContaining("end date");

        f.setEndDate(LocalDate.of(2026, 7, 12));
        when(examRepository.existsByNameIgnoreCaseAndAcademicYearIdAndSchoolClassId("Unit Test 1", 1L, 8L)).thenReturn(true);
        assertThatThrownBy(() -> service.create(f)).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void reportCardRequiresPublishedExam() {
        assertThatThrownBy(() -> service.reportCard(100L, 11L)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("not published");
    }
}
