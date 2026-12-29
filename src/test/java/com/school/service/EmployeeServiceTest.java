package com.school.service;

import com.school.dto.EmployeeForm;
import com.school.entity.Employee;
import com.school.entity.Teacher;
import com.school.entity.User;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.Gender;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.mapper.EmployeeMapper;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.repository.SectionRepository;
import com.school.repository.TeacherRepository;
import com.school.repository.TimetableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock EmployeeRepository employeeRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock SectionRepository sectionRepository;
    @Mock TimetableRepository timetableRepository;
    @Mock SalaryPaymentRepository salaryPaymentRepository;
    @Mock UserService userService;
    @Mock AuditService auditService;

    EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(employeeRepository, teacherRepository, sectionRepository, timetableRepository,
                salaryPaymentRepository, userService, new EmployeeMapper(), auditService);
    }

    private EmployeeForm form(EmployeeType type) {
        EmployeeForm f = new EmployeeForm();
        f.setFirstName("Neha");
        f.setLastName("Joshi");
        f.setGender(Gender.FEMALE);
        f.setPhone("9876500000");
        f.setEmail("neha@example.com");
        f.setDesignation("TGT Maths");
        f.setEmployeeType(type);
        f.setJoiningDate(LocalDate.of(2026, 4, 1));
        f.setStatus(EmployeeStatus.ACTIVE);
        f.setQualification("M.Sc.");
        return f;
    }

    private Employee employee(Long id, EmployeeType type) {
        Employee e = new Employee();
        e.setId(id);
        e.setEmployeeCode("EMP-000" + id);
        e.setFirstName("Neha");
        e.setEmployeeType(type);
        e.setStatus(EmployeeStatus.ACTIVE);
        return e;
    }

    @Test
    void createGeneratesCodeAndTeacherRow() {
        when(employeeRepository.findMaxId()).thenReturn(8L);
        when(employeeRepository.existsByEmployeeCodeIgnoreCase("EMP-0009")).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("neha@example.com")).thenReturn(false);
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> {
            Employee e = inv.getArgument(0);
            e.setId(9L);
            return e;
        });

        Employee saved = service.create(form(EmployeeType.TEACHING));

        assertThat(saved.getEmployeeCode()).isEqualTo("EMP-0009");
        ArgumentCaptor<Teacher> teacher = ArgumentCaptor.forClass(Teacher.class);
        verify(teacherRepository).save(teacher.capture());
        assertThat(teacher.getValue().getEmployee()).isSameAs(saved);
        assertThat(teacher.getValue().getQualification()).isEqualTo("M.Sc.");
        verify(auditService).log(eq("CREATE"), eq("Employee"), eq(9L), anyString());
    }

    @Test
    void createNonTeachingHasNoTeacherRow() {
        when(employeeRepository.findMaxId()).thenReturn(null);
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));
        EmployeeForm f = form(EmployeeType.NON_TEACHING);
        f.setEmail(null);

        Employee saved = service.create(f);

        assertThat(saved.getEmployeeCode()).isEqualTo("EMP-0001");
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void duplicateCodeRejected() {
        EmployeeForm f = form(EmployeeType.TEACHING);
        f.setEmployeeCode("emp-0001");
        when(employeeRepository.existsByEmployeeCodeIgnoreCase("EMP-0001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(f)).isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("EMP-0001");
    }

    @Test
    void duplicateEmailRejected() {
        when(employeeRepository.findMaxId()).thenReturn(8L);
        when(employeeRepository.existsByEmailIgnoreCase("neha@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(form(EmployeeType.TEACHING)))
                .isInstanceOf(DuplicateResourceException.class).hasMessageContaining("Email");
    }

    @Test
    void changingAwayFromTeachingBlockedWhenTeacherIsReferenced() {
        Employee e = employee(1L, EmployeeType.TEACHING);
        Teacher t = new Teacher();
        t.setId(11L);
        t.setEmployee(e);
        when(employeeRepository.findWithUserById(1L)).thenReturn(Optional.of(e));
        when(teacherRepository.findByEmployeeId(1L)).thenReturn(Optional.of(t));
        when(sectionRepository.existsByClassTeacherId(11L)).thenReturn(true);

        EmployeeForm f = form(EmployeeType.NON_TEACHING);
        f.setEmail(null);
        assertThatThrownBy(() -> service.update(1L, f)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("class teacher");
        verify(teacherRepository, never()).delete(any());
    }

    @Test
    void changingToTeachingCreatesTeacherRow() {
        Employee e = employee(7L, EmployeeType.NON_TEACHING);
        when(employeeRepository.findWithUserById(7L)).thenReturn(Optional.of(e));
        when(teacherRepository.findByEmployeeId(7L)).thenReturn(Optional.empty());
        EmployeeForm f = form(EmployeeType.TEACHING);
        f.setEmail(null);

        service.update(7L, f);

        verify(teacherRepository).save(any(Teacher.class));
        assertThat(e.getEmployeeType()).isEqualTo(EmployeeType.TEACHING);
        assertThat(e.getEmployeeCode()).isEqualTo("EMP-0007");
    }

    @Test
    void deleteBlockedBySalaryPayments() {
        when(employeeRepository.findWithUserById(3L)).thenReturn(Optional.of(employee(3L, EmployeeType.TEACHING)));
        when(salaryPaymentRepository.existsByEmployeeId(3L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(3L)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("status");
        verify(employeeRepository, never()).delete(any());
    }

    @Test
    void teachingStaffLoginAlwaysGetsTeacherRole() {
        Employee e = employee(2L, EmployeeType.TEACHING);
        when(employeeRepository.findWithUserById(2L)).thenReturn(Optional.of(e));
        User u = new User();
        u.setUsername("emp-0002");
        when(userService.createLinkedAccount(eq("emp-0002"), any(), any(), eq(RoleName.TEACHER), anyString())).thenReturn(u);

        String pwd = service.createLoginAccount(2L, RoleName.ACCOUNTANT);

        assertThat(pwd).hasSize(10);
        assertThat(e.getUser()).isSameAs(u);
    }

    @Test
    void nonTeachingLoginRequiresAllowedRole() {
        when(employeeRepository.findWithUserById(7L)).thenReturn(Optional.of(employee(7L, EmployeeType.NON_TEACHING)));

        assertThatThrownBy(() -> service.createLoginAccount(7L, RoleName.OWNER)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.createLoginAccount(7L, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void secondLoginRejected() {
        Employee e = employee(1L, EmployeeType.TEACHING);
        User u = new User();
        u.setUsername("teacher");
        e.setUser(u);
        when(employeeRepository.findWithUserById(1L)).thenReturn(Optional.of(e));

        assertThatThrownBy(() -> service.createLoginAccount(1L, null)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("already has a login");
    }
}
