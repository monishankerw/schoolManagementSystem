package com.school.service;

import com.school.dto.AttendanceSheetForm;
import com.school.dto.AttendanceSummary;
import com.school.entity.Parent;
import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.StudentAttendance;
import com.school.entity.User;
import com.school.entity.enums.AttendanceStatus;
import com.school.exception.BusinessException;
import com.school.repository.SectionRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import com.school.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StudentAttendanceServiceTest {

    @Mock
    com.school.email.EmailEvents emailEvents;

    @Mock com.school.repository.BulkSaveRepository bulkSave;
    @Mock StudentAttendanceRepository attendanceRepository;
    @Mock StudentRepository studentRepository;
    @Mock SectionRepository sectionRepository;
    @Mock CurrentUserService currentUserService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;
    @Mock LeaveService leaveService;
    @InjectMocks StudentAttendanceService service;

    private Section section;
    private Student s1;
    private Student s2;
    private User parentUser;

    @BeforeEach
    void setUp() {
        SchoolClass c = new SchoolClass();
        c.setName("Class 8");
        section = new Section();
        section.setId(10L);
        section.setName("A");
        section.setSchoolClass(c);
        parentUser = new User();
        parentUser.setId(99L);
        Parent parent = new Parent();
        parent.setUser(parentUser);
        s1 = student(1L, "Rahul", 1, parent);
        s2 = student(2L, "Sneha", 2, null);
        when(sectionRepository.findWithDetailsById(10L)).thenReturn(Optional.of(section));
        when(studentRepository.findActiveBySection(10L)).thenReturn(List.of(s1, s2));
    }

    private Student student(Long id, String name, int roll, Parent parent) {
        Student s = new Student();
        s.setId(id);
        s.setFirstName(name);
        s.setRollNumber(roll);
        s.setAdmissionNo("ADM" + id);
        s.setSection(section);
        s.setParent(parent);
        return s;
    }

    private AttendanceSheetForm form(LocalDate date, AttendanceSheetForm.Row... rows) {
        AttendanceSheetForm f = new AttendanceSheetForm();
        f.setSectionId(10L);
        f.setDate(date);
        f.setRows(new java.util.ArrayList<>(List.of(rows)));
        return f;
    }

    @Test
    void sheetDefaultsToPresentAndPrefillsExisting() {
        StudentAttendance a = new StudentAttendance();
        a.setStudent(s2);
        a.setStatus(AttendanceStatus.LATE);
        a.setRemarks("Bus late");
        when(attendanceRepository.findByDateAndStudentIds(any(), anyCollection())).thenReturn(List.of(a));

        AttendanceSheetForm sheet = service.sheet(10L, LocalDate.now());

        assertThat(sheet.getRows()).hasSize(2);
        assertThat(sheet.getRows().get(0).getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(sheet.getRows().get(1).getStatus()).isEqualTo(AttendanceStatus.LATE);
        assertThat(sheet.getRows().get(1).getRemarks()).isEqualTo("Bus late");
    }

    @Test
    void rejectsFutureDate() {
        AttendanceSheetForm f = form(LocalDate.now().plusDays(1), new AttendanceSheetForm.Row(1L, AttendanceStatus.PRESENT, null));
        assertThatThrownBy(() -> service.saveSheet(f)).isInstanceOf(BusinessException.class).hasMessageContaining("future");
        verify(bulkSave, never()).saveStudentAttendance(any());
    }

    @Test
    void rejectsStudentNotInSection() {
        AttendanceSheetForm f = form(LocalDate.now(), new AttendanceSheetForm.Row(1L, AttendanceStatus.PRESENT, null),
                new AttendanceSheetForm.Row(777L, AttendanceStatus.PRESENT, null));
        assertThatThrownBy(() -> service.saveSheet(f)).isInstanceOf(BusinessException.class).hasMessageContaining("not enrolled");
        verify(bulkSave, never()).saveStudentAttendance(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void upsertsAndNotifiesParentOfNewAbsence() {
        StudentAttendance existing = new StudentAttendance();
        existing.setId(5L);
        existing.setStudent(s2);
        existing.setStatus(AttendanceStatus.ABSENT);
        when(attendanceRepository.findByDateAndStudentIds(any(), anyCollection())).thenReturn(List.of(existing));

        int saved = service.saveSheet(form(LocalDate.now(),
                new AttendanceSheetForm.Row(1L, AttendanceStatus.ABSENT, " sick "),
                new AttendanceSheetForm.Row(2L, AttendanceStatus.PRESENT, null)));

        assertThat(saved).isEqualTo(2);
        ArgumentCaptor<List<StudentAttendance>> captor = ArgumentCaptor.forClass(List.class);
        verify(bulkSave).saveStudentAttendance(captor.capture());
        List<StudentAttendance> list = captor.getValue();
        assertThat(list.get(0).getId()).isNull();
        assertThat(list.get(0).getRemarks()).isEqualTo("sick");
        assertThat(list.get(1)).isSameAs(existing);
        assertThat(existing.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        verify(notificationService, times(1)).notify(eq(parentUser), anyString(), anyString(), anyString());
    }

    @Test
    void doesNotRenotifyWhenAlreadyAbsent() {
        StudentAttendance existing = new StudentAttendance();
        existing.setStudent(s1);
        existing.setStatus(AttendanceStatus.ABSENT);
        when(attendanceRepository.findByDateAndStudentIds(any(), anyCollection())).thenReturn(List.of(existing));

        service.saveSheet(form(LocalDate.now(), new AttendanceSheetForm.Row(1L, AttendanceStatus.ABSENT, null)));

        verify(notificationService, never()).notify(any(), anyString(), anyString(), anyString());
    }

    @Test
    void summaryCountsAttendedStatuses() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        when(attendanceRepository.countByStatusForStudent(1L, from, to)).thenReturn(List.of(
                new Object[]{AttendanceStatus.PRESENT, 6L}, new Object[]{AttendanceStatus.LATE, 1L},
                new Object[]{AttendanceStatus.HALF_DAY, 1L}, new Object[]{AttendanceStatus.ABSENT, 2L}));

        AttendanceSummary s = service.summary(1L, from, to);

        assertThat(s.getTotal()).isEqualTo(10);
        assertThat(s.getAttended()).isEqualTo(8);
        assertThat(s.getPercent()).isEqualTo(80.0);
    }

    @Test
    void historyRejectsInvertedRange() {
        assertThatThrownBy(() -> service.history(1L, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void monthlyReportBuildsRowPerStudent() {
        when(attendanceRepository.countByStatusForSection(eq(10L), any(), any())).thenReturn(List.of(
                new Object[]{1L, AttendanceStatus.PRESENT, 3L}, new Object[]{1L, AttendanceStatus.ABSENT, 1L}));

        var report = service.monthlyReport(10L, java.time.YearMonth.of(2026, 12));

        assertThat(report).hasSize(2);
        assertThat(report.get(0).getSummary().getPercent()).isEqualTo(75.0);
        assertThat(report.get(1).getSummary().isHasData()).isFalse();
    }
}
