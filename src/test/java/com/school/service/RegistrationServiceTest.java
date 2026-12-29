package com.school.service;

import com.school.config.AppProperties;
import com.school.dto.auth.RegistrationForm;
import com.school.dto.auth.RegistrationType;
import com.school.entity.Parent;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.RoleName;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.ParentRepository;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock StudentRepository studentRepository;
    @Mock ParentRepository parentRepository;
    @Mock UserService userService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;

    private AppProperties properties;
    private RegistrationService service;
    private Student student;
    private Parent parent;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        properties.getRegistration().setEnabled(true);
        service = new RegistrationService(studentRepository, parentRepository, userService, notificationService,
                auditService, properties);
        parent = new Parent();
        parent.setFatherName("Ramesh Kumar");
        parent.setPrimaryPhone("9876500001");
        parent.setSecondaryPhone("9876511111");
        student = new Student();
        student.setId(1L);
        student.setAdmissionNo("ADM1");
        student.setFirstName("Rahul");
        student.setDateOfBirth(LocalDate.of(2013, 5, 14));
        student.setStatus(StudentStatus.ACTIVE);
        student.setParent(parent);
        lenient().when(studentRepository.findByAdmissionNoForUpdate("ADM1")).thenReturn(Optional.of(student));
        lenient().when(userService.createSelfRegisteredAccount(any(), any(), any(), any(), any())).thenAnswer(inv -> {
            User u = new User();
            u.setId(9L);
            u.setUsername(inv.getArgument(0));
            u.setFullName(inv.getArgument(1));
            return u;
        });
    }

    private RegistrationForm form(RegistrationType type) {
        RegistrationForm f = new RegistrationForm();
        f.setAccountType(type);
        f.setAdmissionNo(" ADM1 ");
        f.setUsername("rk");
        f.setPassword("Secret123");
        f.setConfirmPassword("Secret123");
        return f;
    }

    @Test
    void parentWithSecondaryPhoneIsLinked() {
        RegistrationForm f = form(RegistrationType.PARENT);
        f.setParentPhone("9876511111");
        User u = service.register(f);
        assertThat(parent.getUser()).isSameAs(u);
        verify(userService).createSelfRegisteredAccount(eq("rk"), eq("Ramesh Kumar"), any(), eq(RoleName.PARENT), eq("Secret123"));
        verify(auditService).log(eq("REGISTER"), eq("User"), eq(9L), any());
    }

    @Test
    void wrongPhoneIsRejectedGenerically() {
        RegistrationForm f = form(RegistrationType.PARENT);
        f.setParentPhone("9000000000");
        assertThatThrownBy(() -> service.register(f)).isInstanceOf(BusinessException.class)
                .hasMessage(RegistrationService.MISMATCH);
        verify(userService, never()).createSelfRegisteredAccount(any(), any(), any(), any(), any());
    }

    @Test
    void unknownOrInactiveAdmissionIsRejectedGenerically() {
        student.setStatus(StudentStatus.TRANSFERRED);
        RegistrationForm f = form(RegistrationType.STUDENT);
        f.setDateOfBirth(student.getDateOfBirth());
        assertThatThrownBy(() -> service.register(f)).hasMessage(RegistrationService.MISMATCH);
    }

    @Test
    void studentNeedsMatchingDateOfBirth() {
        RegistrationForm f = form(RegistrationType.STUDENT);
        f.setDateOfBirth(LocalDate.of(2013, 5, 15));
        assertThatThrownBy(() -> service.register(f)).hasMessage(RegistrationService.MISMATCH);
        f.setDateOfBirth(LocalDate.of(2013, 5, 14));
        assertThat(service.register(f)).isSameAs(student.getUser());
    }

    @Test
    void existingAccountIsNotOverwritten() {
        parent.setUser(new User());
        RegistrationForm f = form(RegistrationType.PARENT);
        f.setParentPhone("9876500001");
        assertThatThrownBy(() -> service.register(f)).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void disabledRegistrationIsRefused() {
        properties.getRegistration().setEnabled(false);
        assertThatThrownBy(() -> service.register(form(RegistrationType.PARENT))).hasMessageContaining("disabled");
    }
}
