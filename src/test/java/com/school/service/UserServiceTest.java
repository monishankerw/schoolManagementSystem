package com.school.service;

import com.school.dto.PasswordChangeForm;
import com.school.dto.UserForm;
import com.school.entity.Role;
import com.school.entity.User;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.RoleRepository;
import com.school.repository.UserRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock CurrentUserService currentUserService;
    @Mock AuditService auditService;
    @Mock com.school.repository.StudentRepository studentRepository;
    @Mock com.school.repository.ParentRepository parentRepository;
    @Mock com.school.repository.EmployeeRepository employeeRepository;
    @Mock com.school.service.PasswordResetService passwordResets;
    @Mock com.school.security.UserSessions sessions;
    @InjectMocks UserService userService;

    private UserForm form(String password) {
        UserForm f = new UserForm();
        f.setUsername("cashier");
        f.setFullName("Cash Ier");
        f.setPassword(password);
        f.setRoles(Set.of("ROLE_ACCOUNTANT"));
        return f;
    }

    @Test
    void createsUserWithEncodedPassword() {
        when(userRepository.existsByUsernameIgnoreCase("cashier")).thenReturn(false);
        when(roleRepository.findByNameIn(Set.of("ROLE_ACCOUNTANT"))).thenReturn(List.of(new Role("ROLE_ACCOUNTANT", "")));
        when(passwordEncoder.encode("Secret123")).thenReturn("hash");
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        User u = userService.save(form("Secret123"));
        assertThat(u.getPassword()).isEqualTo("hash");
        assertThat(u.getRoles()).extracting(Role::getName).containsExactly("ROLE_ACCOUNTANT");
    }

    @Test
    void rejectsDuplicateUsername() {
        when(userRepository.existsByUsernameIgnoreCase("cashier")).thenReturn(true);
        assertThatThrownBy(() -> userService.save(form("Secret123"))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void rejectsWeakPassword() {
        when(roleRepository.findByNameIn(any())).thenReturn(List.of(new Role("ROLE_ACCOUNTANT", "")));
        assertThatThrownBy(() -> userService.save(form("short"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> userService.save(form("onlyletters"))).isInstanceOf(BusinessException.class);
    }

    @Test
    void adminCannotDisableSelf() {
        User admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setPassword("x");
        admin.setFullName("Admin");
        when(currentUserService.principal()).thenReturn(Optional.of(new SecurityUser(admin)));
        assertThatThrownBy(() -> userService.toggleEnabled(1L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void changePasswordRequiresCurrentPassword() {
        User me = new User();
        me.setPassword("hash");
        when(currentUserService.requireCurrentUser()).thenReturn(me);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        PasswordChangeForm f = new PasswordChangeForm();
        f.setCurrentPassword("wrong");
        f.setNewPassword("NewPass123");
        f.setConfirmPassword("NewPass123");
        assertThatThrownBy(() -> userService.changeOwnPassword(f)).hasMessageContaining("incorrect");
    }
}
