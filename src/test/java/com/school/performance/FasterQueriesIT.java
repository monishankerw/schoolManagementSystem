package com.school.performance;

import com.school.dto.DashboardStats;
import com.school.dto.PayrollRow;
import com.school.dto.SchoolForm;
import com.school.entity.AcademicYear;
import com.school.entity.Mark;
import com.school.entity.Notification;
import com.school.entity.StudentAttendance;
import com.school.entity.TeacherAttendance;
import com.school.entity.User;
import com.school.entity.enums.AttendanceStatus;
import com.school.entity.enums.BookIssueStatus;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.StudentStatus;
import com.school.repository.*;
import com.school.service.AcademicYearService;
import com.school.service.DashboardService;
import com.school.service.SalaryService;
import com.school.service.SchoolService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The combined queries, batch inserts and cached values must give the same answers as the simple ones. */
@SpringBootTest
@ActiveProfiles("test")
class FasterQueriesIT {

    @Autowired DashboardService dashboardService;
    @Autowired SalaryService salaryService;
    @Autowired SchoolService schoolService;
    @Autowired AcademicYearService yearService;
    @Autowired BulkSaveRepository bulkSave;
    @Autowired StudentRepository students;
    @Autowired TeacherRepository teachers;
    @Autowired EmployeeRepository employees;
    @Autowired SchoolClassRepository classes;
    @Autowired SubjectRepository subjects;
    @Autowired ExamRepository exams;
    @Autowired MarkRepository marks;
    @Autowired FeePaymentRepository payments;
    @Autowired FeeStructureRepository structures;
    @Autowired BookIssueRepository issues;
    @Autowired StudentTransportRepository transport;
    @Autowired StudentAttendanceRepository attendance;
    @Autowired TeacherAttendanceRepository teacherAttendance;
    @Autowired NotificationRepository notifications;
    @Autowired UserRepository users;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    @Test
    void dashboardMatchesTheSeparateQueries() {
        LocalDate today = LocalDate.now();
        Long year = yearService.requireCurrent().getId();
        YearMonth month = YearMonth.from(today);
        DashboardStats s = dashboardService.stats();

        assertThat(s.getTotalStudents()).isPositive().isEqualTo(students.countByStatus(StudentStatus.ACTIVE));
        assertThat(s.getTotalTeachers()).isPositive().isEqualTo(teachers.countActive());
        assertThat(s.getTotalEmployees()).isPositive().isEqualTo(employees.countByStatus(EmployeeStatus.ACTIVE));
        assertThat(s.getTotalClasses()).isPositive().isEqualTo(classes.count());
        assertThat(s.getFeesCollectedYear()).isPositive().isEqualByComparingTo(payments.totalCollectedForYear(year));
        assertThat(s.getFeesExpectedYear()).isPositive().isEqualByComparingTo(structures.totalExpectedForYear(year));
        assertThat(s.getFeesCollectedMonth())
                .isEqualByComparingTo(payments.totalCollectedBetween(month.atDay(1), month.atEndOfMonth()));
        assertThat(s.getBooksIssued()).isEqualTo(issues.countByStatus(BookIssueStatus.ISSUED));
        assertThat(s.getBooksOverdue()).isEqualTo(issues.countByStatusAndDueDateBefore(BookIssueStatus.ISSUED, today));
        assertThat(s.getTransportStudents()).isEqualTo(transport.countByActiveTrue());
        assertThat(s.getAttendanceMarkedToday()).isEqualTo(attendance.countByAttendanceDate(today));
        assertThat(s.getClassCounts().stream().mapToLong(Long::longValue).sum()).isEqualTo(s.getTotalStudents());
        assertThat(s.getGenderCounts().stream().mapToLong(Long::longValue).sum()).isEqualTo(s.getTotalStudents());
    }

    @Test
    @Transactional
    void payrollPaidDaysMatchThePerEmployeeCalculation() {
        YearMonth month = YearMonth.now();
        Long employeeId = salaryService.structures().stream().map(x -> x.getEmployee().getId())
                .filter(id -> teachers.findByEmployeeId(id).isPresent()).findFirst().orElseThrow();
        teacherAttendance.deleteAllInBatch();
        TeacherAttendance present = teacherDay(employeeId, month.atDay(1), AttendanceStatus.PRESENT);
        TeacherAttendance absent = teacherDay(employeeId, month.atDay(2), AttendanceStatus.ABSENT);
        bulkSave.saveTeacherAttendance(List.of(present, absent));

        List<PayrollRow> rows = salaryService.payroll(month.toString());
        assertThat(rows).isNotEmpty().allSatisfy(r -> assertThat(r.getComputation().getPaidDays())
                .isEqualTo(salaryService.defaultPaidDays(r.getEmployee().getId(), month, month.lengthOfMonth())));
        assertThat(rows).filteredOn(r -> r.getEmployee().getId().equals(employeeId)).singleElement()
                .satisfies(r -> assertThat(r.getComputation().getPaidDays()).isEqualTo(1));
    }

    private TeacherAttendance teacherDay(Long employeeId, LocalDate day, AttendanceStatus status) {
        TeacherAttendance a = new TeacherAttendance();
        a.setTeacher(teachers.findByEmployeeId(employeeId).orElseThrow());
        a.setAttendanceDate(day);
        a.setStatus(status);
        a.setCheckIn(LocalTime.of(7, 45));
        return a;
    }

    @Test
    @Transactional
    void batchInsertedRowsReadBackThroughHibernate() {
        LocalDate day = LocalDate.of(2001, 2, 3);
        User user = users.findByUsernameIgnoreCase("admin").orElseThrow();
        var active = students.findAll().stream().filter(s -> s.getStatus() == StudentStatus.ACTIVE).limit(5).toList();

        bulkSave.saveStudentAttendance(active.stream().map(s -> {
            StudentAttendance a = new StudentAttendance();
            a.setStudent(s);
            a.setAttendanceDate(day);
            a.setStatus(AttendanceStatus.LATE);
            a.setRemarks("Bus late");
            a.setMarkedBy(user);
            return a;
        }).toList());
        List<StudentAttendance> saved = attendance.findByDateAndStudentIds(day, active.stream().map(s -> s.getId()).toList());
        assertThat(saved).hasSize(active.size()).allSatisfy(a -> {
            assertThat(a.getStatus()).isEqualTo(AttendanceStatus.LATE);
            assertThat(a.getRemarks()).isEqualTo("Bus late");
            assertThat(a.getMarkedBy().getId()).isEqualTo(user.getId());
            assertThat(a.getCreatedAt()).isNotNull();
        });

        Long employeeId = teachers.findAllActive().get(0).getEmployee().getId();
        bulkSave.saveTeacherAttendance(List.of(teacherDay(employeeId, day, AttendanceStatus.PRESENT)));
        assertThat(teacherAttendance.findByAttendanceDate(day)).singleElement()
                .satisfies(a -> assertThat(a.getCheckIn()).isEqualTo(LocalTime.of(7, 45)));

        marks.deleteAllInBatch();
        Mark m = new Mark();
        m.setExam(exams.findAll().get(0));
        m.setStudent(active.get(0));
        m.setSubject(subjects.findAll().get(0));
        m.setMaxMarks(new BigDecimal("100"));
        m.setMarksObtained(new BigDecimal("72.5"));
        m.setGrade("B1");
        bulkSave.saveMarks(List.of(m));
        assertThat(marks.findAll()).singleElement().satisfies(x -> {
            assertThat(x.getMarksObtained()).isEqualByComparingTo("72.5");
            assertThat(x.getGrade()).isEqualTo("B1");
            assertThat(x.isAbsent()).isFalse();
        });

        long unread = notifications.countByUserIdAndSeenFalse(user.getId());
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle("Title");
        n.setMessage("Message");
        bulkSave.saveNotifications(List.of(n));
        assertThat(notifications.countByUserIdAndSeenFalse(user.getId())).isEqualTo(unread + 1);
    }

    @Test
    @Transactional
    void batchInsertStillRejectsDuplicates() {
        StudentAttendance a = new StudentAttendance();
        a.setStudent(students.findAll().get(0));
        a.setAttendanceDate(LocalDate.of(2001, 2, 4));
        a.setStatus(AttendanceStatus.PRESENT);
        bulkSave.saveStudentAttendance(List.of(a));
        assertThatThrownBy(() -> bulkSave.saveStudentAttendance(List.of(a))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void changesShowAtOnceDespiteTheCache() {
        String name = schoolService.getSchool().getName();
        rename("Changed School");
        assertThat(schoolService.getSchool().getName()).isEqualTo("Changed School");
        rename(name);
        assertThat(schoolService.getSchool().getName()).isEqualTo(name);

        AcademicYear current = yearService.findCurrent().orElseThrow();
        Long other = tx.execute(t -> {
            AcademicYear y = new AcademicYear();
            y.setName("2001-02");
            y.setStartDate(LocalDate.of(2001, 4, 1));
            y.setEndDate(LocalDate.of(2002, 3, 31));
            em.persist(y);
            return y.getId();
        });
        yearService.makeCurrent(other);
        assertThat(yearService.findCurrent().orElseThrow().getId()).isEqualTo(other);
        yearService.makeCurrent(current.getId());
        assertThat(yearService.findCurrent().orElseThrow().getId()).isEqualTo(current.getId());
        tx.executeWithoutResult(t -> em.remove(em.find(AcademicYear.class, other)));
    }

    private void rename(String name) {
        SchoolForm f = new SchoolForm();
        org.springframework.beans.BeanUtils.copyProperties(schoolService.getSchool(), f);
        f.setName(name);
        schoolService.update(f);
    }
}
