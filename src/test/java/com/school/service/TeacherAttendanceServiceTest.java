package com.school.service;

import com.school.dto.TeacherAttendanceReportRow;
import com.school.dto.TeacherAttendanceSheetForm;
import com.school.entity.Employee;
import com.school.entity.Teacher;
import com.school.entity.TeacherAttendance;
import com.school.entity.enums.AttendanceStatus;
import com.school.exception.BusinessException;
import com.school.repository.TeacherAttendanceRepository;
import com.school.repository.TeacherRepository;
import com.school.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeacherAttendanceServiceTest {

    @Mock com.school.repository.BulkSaveRepository bulkSave;
    @Mock TeacherRepository teacherRepository;
    @Mock TeacherAttendanceRepository attendanceRepository;
    @Mock CurrentUserService currentUserService;
    @Mock AuditService auditService;

    TeacherAttendanceService service;
    Teacher t1;
    Teacher t2;

    @BeforeEach
    void setUp() {
        service = new TeacherAttendanceService(teacherRepository, attendanceRepository, currentUserService, auditService,
                bulkSave);
        t1 = teacher(1L, "EMP-0001", "Anita");
        t2 = teacher(2L, "EMP-0002", "Rajesh");
    }

    private static Teacher teacher(Long id, String code, String name) {
        Employee e = new Employee();
        e.setId(id + 100);
        e.setEmployeeCode(code);
        e.setFirstName(name);
        Teacher t = new Teacher();
        t.setId(id);
        t.setEmployee(e);
        return t;
    }

    private static TeacherAttendanceSheetForm.Row row(Long teacherId, AttendanceStatus status) {
        TeacherAttendanceSheetForm.Row r = new TeacherAttendanceSheetForm.Row();
        r.setTeacherId(teacherId);
        r.setStatus(status);
        r.setCheckIn(LocalTime.of(7, 45));
        r.setCheckOut(LocalTime.of(14, 30));
        return r;
    }

    private static TeacherAttendanceSheetForm sheet(LocalDate date, TeacherAttendanceSheetForm.Row... rows) {
        TeacherAttendanceSheetForm f = new TeacherAttendanceSheetForm();
        f.setDate(date);
        f.setRows(new ArrayList<>(List.of(rows)));
        return f;
    }

    @Test
    void loadSheetMergesExistingEntries() {
        LocalDate day = LocalDate.now().minusDays(1);
        TeacherAttendance a = new TeacherAttendance();
        a.setTeacher(t1);
        a.setStatus(AttendanceStatus.LATE);
        when(attendanceRepository.findByDateWithTeacher(day)).thenReturn(List.of(a));
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1, t2));

        TeacherAttendanceSheetForm form = service.loadSheet(day);

        assertThat(form.getRows()).hasSize(2);
        assertThat(form.getRows().get(0).getStatus()).isEqualTo(AttendanceStatus.LATE);
        assertThat(form.getRows().get(1).getStatus()).isNull();
        assertThat(form.getRows().get(1).getEmployeeCode()).isEqualTo("EMP-0002");
    }

    @Test
    void futureDateRejected() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        assertThatThrownBy(() -> service.loadSheet(tomorrow)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.saveSheet(sheet(tomorrow, row(1L, AttendanceStatus.PRESENT))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("future");
        verify(bulkSave, never()).saveTeacherAttendance(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveUpdatesExistingAndInsertsNew() {
        LocalDate day = LocalDate.now();
        TeacherAttendance existing = new TeacherAttendance();
        existing.setId(9L);
        existing.setTeacher(t1);
        existing.setAttendanceDate(day);
        existing.setStatus(AttendanceStatus.PRESENT);
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1, t2));
        when(attendanceRepository.findByDateWithTeacher(day)).thenReturn(List.of(existing));

        int saved = service.saveSheet(sheet(day, row(1L, AttendanceStatus.ABSENT), row(2L, AttendanceStatus.PRESENT)));

        assertThat(saved).isEqualTo(2);
        ArgumentCaptor<List<TeacherAttendance>> captor = ArgumentCaptor.forClass(List.class);
        verify(bulkSave).saveTeacherAttendance(captor.capture());
        List<TeacherAttendance> list = captor.getValue();
        assertThat(list.get(0)).isSameAs(existing);
        assertThat(existing.getStatus()).isEqualTo(AttendanceStatus.ABSENT);
        assertThat(existing.getCheckIn()).isNull();
        assertThat(list.get(1).getId()).isNull();
        assertThat(list.get(1).getTeacher()).isSameAs(t2);
        assertThat(list.get(1).getAttendanceDate()).isEqualTo(day);
        assertThat(list.get(1).getCheckIn()).isEqualTo(LocalTime.of(7, 45));
    }

    @Test
    void unknownTeacherRejected() {
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1));
        when(attendanceRepository.findByDateWithTeacher(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.saveSheet(sheet(LocalDate.now(), row(99L, AttendanceStatus.PRESENT))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("not an active teacher");
    }

    @Test
    void checkOutBeforeCheckInRejected() {
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1));
        when(attendanceRepository.findByDateWithTeacher(any())).thenReturn(List.of());
        TeacherAttendanceSheetForm.Row r = row(1L, AttendanceStatus.PRESENT);
        r.setCheckOut(LocalTime.of(7, 0));

        assertThatThrownBy(() -> service.saveSheet(sheet(LocalDate.now(), r)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Check-out");
    }

    @Test
    void missingStatusRejected() {
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1));
        when(attendanceRepository.findByDateWithTeacher(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.saveSheet(sheet(LocalDate.now(), row(1L, null))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("status");
    }

    @Test
    void monthlyReportCountsPerStatus() {
        when(teacherRepository.findAllActive()).thenReturn(List.of(t1, t2));
        when(attendanceRepository.countByTeacherAndStatus(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(new Object[]{1L, AttendanceStatus.PRESENT, 18L},
                        new Object[]{1L, AttendanceStatus.ABSENT, 1L},
                        new Object[]{1L, AttendanceStatus.LATE, 1L},
                        new Object[]{2L, AttendanceStatus.LEAVE, 2L}));

        List<TeacherAttendanceReportRow> rows = service.monthlyReport("2026-11");

        assertThat(rows).hasSize(2);
        TeacherAttendanceReportRow r1 = rows.get(0);
        assertThat(r1.getPresent()).isEqualTo(18);
        assertThat(r1.getAbsent()).isEqualTo(1);
        assertThat(r1.getLate()).isEqualTo(1);
        assertThat(r1.getTotal()).isEqualTo(20);
        assertThat(r1.getAttendancePercent()).isEqualTo(95.0);
        assertThat(rows.get(1).getLeave()).isEqualTo(2);
        assertThat(rows.get(1).getAttendancePercent()).isEqualTo(0.0);
    }

    @Test
    void invalidMonthRejected() {
        assertThatThrownBy(() -> service.monthlyReport("2026-13")).isInstanceOf(BusinessException.class);
    }
}
