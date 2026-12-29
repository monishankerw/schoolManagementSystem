package com.school.service;

import com.school.dto.StudentForm;
import com.school.entity.AcademicYear;
import com.school.entity.Parent;
import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.enums.Gender;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.mapper.StudentMapper;
import com.school.repository.AdmissionRepository;
import com.school.repository.FeePaymentRepository;
import com.school.repository.ParentRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    com.school.email.EmailEvents emailEvents;

    @Mock StudentRepository studentRepository;
    @Mock ParentRepository parentRepository;
    @Mock SectionRepository sectionRepository;
    @Mock AdmissionRepository admissionRepository;
    @Mock FeePaymentRepository feePaymentRepository;
    @Mock AcademicYearService academicYearService;
    @Mock UserService userService;
    @Mock AuditService auditService;
    @Mock StudentAttendanceRepository attendanceRepository;

    private StudentService service;
    private Section section;

    @BeforeEach
    void setUp() {
        service = new StudentService(studentRepository, parentRepository, sectionRepository, admissionRepository,
                feePaymentRepository, academicYearService, userService, new StudentMapper(), auditService, attendanceRepository, emailEvents);
        SchoolClass cls = new SchoolClass();
        cls.setId(9L);
        cls.setName("Class 8");
        section = new Section();
        section.setId(2L);
        section.setName("A");
        section.setSchoolClass(cls);
        section.setCapacity(2);
        lenient().when(sectionRepository.findWithDetailsById(2L)).thenReturn(Optional.of(section));
        lenient().when(academicYearService.requireCurrent()).thenReturn(new AcademicYear());
        lenient().when(parentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(studentRepository.save(any())).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(50L);
            return s;
        });
    }

    private StudentForm form() {
        StudentForm f = new StudentForm();
        f.setFirstName("Asha");
        f.setDateOfBirth(LocalDate.of(2014, 1, 1));
        f.setGender(Gender.FEMALE);
        f.setAdmissionDate(LocalDate.of(2026, 4, 1));
        f.setSectionId(2L);
        f.setStatus(StudentStatus.ACTIVE);
        f.setFatherName("Raj");
        f.setParentPhone("9876543210");
        return f;
    }

    @Test
    void admitGeneratesAdmissionNumberAndRoll() {
        when(studentRepository.findMaxId()).thenReturn(41L);
        when(studentRepository.existsByAdmissionNoIgnoreCase(anyString())).thenReturn(false);
        when(studentRepository.countBySectionIdAndStatus(2L, StudentStatus.ACTIVE)).thenReturn(1L);
        when(parentRepository.findFirstByPrimaryPhone("9876543210")).thenReturn(Optional.empty());

        Student s = service.admit(form());

        assertThat(s.getAdmissionNo()).isEqualTo("ADM202600042");
        assertThat(s.getRollNumber()).isEqualTo(2);
        assertThat(s.getParent().getFatherName()).isEqualTo("Raj");
    }

    @Test
    void siblingsShareParentByPhone() {
        Parent existing = new Parent();
        existing.setPrimaryPhone("9876543210");
        existing.setFatherName("Raj");
        when(studentRepository.countBySectionIdAndStatus(2L, StudentStatus.ACTIVE)).thenReturn(0L);
        when(parentRepository.findFirstByPrimaryPhone("9876543210")).thenReturn(Optional.of(existing));

        assertThat(service.admit(form()).getParent()).isSameAs(existing);
    }

    @Test
    void rejectsFullSection() {
        when(studentRepository.countBySectionIdAndStatus(2L, StudentStatus.ACTIVE)).thenReturn(2L);
        assertThatThrownBy(() -> service.admit(form())).isInstanceOf(BusinessException.class).hasMessageContaining("full");
    }

    @Test
    void rejectsDuplicateAdmissionNumber() {
        StudentForm f = form();
        f.setAdmissionNo("adm-1");
        when(studentRepository.countBySectionIdAndStatus(2L, StudentStatus.ACTIVE)).thenReturn(0L);
        when(studentRepository.existsByAdmissionNoIgnoreCase("ADM-1")).thenReturn(true);
        assertThatThrownBy(() -> service.admit(f)).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void rejectsTakenRollNumber() {
        StudentForm f = form();
        f.setRollNumber(5);
        when(studentRepository.countBySectionIdAndStatus(2L, StudentStatus.ACTIVE)).thenReturn(0L);
        when(studentRepository.findMaxId()).thenReturn(1L);
        when(studentRepository.existsBySectionIdAndRollNumber(2L, 5)).thenReturn(true);
        assertThatThrownBy(() -> service.admit(f)).hasMessageContaining("Roll number 5");
    }

    @Test
    void cannotDeleteStudentWithPayments() {
        Student s = new Student();
        s.setId(3L);
        when(studentRepository.findWithDetailsById(3L)).thenReturn(Optional.of(s));
        when(feePaymentRepository.existsByStudentId(3L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(3L)).isInstanceOf(BusinessException.class);
    }
}
