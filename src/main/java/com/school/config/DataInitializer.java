package com.school.config;

import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import com.school.security.PasswordPolicy;
import com.school.tenancy.SchoolScope;
import com.school.tenancy.SchoolDirectory;
import com.school.entity.Employee;
import com.school.entity.Parent;
import com.school.entity.Role;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.RoleName;
import com.school.repository.EmployeeRepository;
import com.school.repository.ParentRepository;
import com.school.repository.RoleRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.Set;

/**
 * Creates the first owner from APP_ADMIN_USERNAME / APP_ADMIN_PASSWORD when the users table is empty,
 * and optionally one login per role (APP_DEMO_USERS=true, password from APP_DEMO_PASSWORD) linked to demo data.
 * No password is ever hard-coded.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AppProperties properties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PasswordEncoder passwordEncoder;
    private final SchoolDirectory schools;
    private final TransactionTemplate tx;

    public DataInitializer(AppProperties properties, UserRepository userRepository, RoleRepository roleRepository,
                           EmployeeRepository employeeRepository, StudentRepository studentRepository,
                           ParentRepository parentRepository, PasswordEncoder passwordEncoder,
                           SchoolDirectory schools, PlatformTransactionManager transactionManager) {
        this.schools = schools;
        this.tx = new TransactionTemplate(transactionManager);
        this.properties = properties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.employeeRepository = employeeRepository;
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        schools.firstSchool().ifPresent(school ->
                SchoolScope.run(school.id(), () -> tx.executeWithoutResult(status -> createSchoolUsers())));
        SchoolScope.run(schools.platform().id(), () -> tx.executeWithoutResult(status -> createSuperAdmin()));
    }

    private void createSuperAdmin() {
        AppProperties.SuperAdmin cfg = properties.getSuperAdmin();
        if (userRepository.count() > 0) {
            return;
        }
        if (!StringUtils.hasText(cfg.getPassword())) {
            return;   // created in the browser instead: FirstAccountService
        }
        if (!PasswordPolicy.isStrong(cfg.getPassword())) {
            log.warn("APP_SUPER_ADMIN_PASSWORD needs 8 to 72 characters with letters and digits: administrator login not created.");
            return;
        }
        createUser(cfg.getUsername(), cfg.getPassword(), "Administrator", cfg.getEmail(), RoleName.SUPER_ADMIN);
        log.info("Created administrator login '{}' (school code {})", cfg.getUsername(), schools.platform().code());
    }

    private void createSchoolUsers() {
        AppProperties.Bootstrap cfg = properties.getBootstrap();
        if (userRepository.count() == 0) {
            if (!StringUtils.hasText(cfg.getAdminPassword())) {
                log.warn("No users exist and APP_ADMIN_PASSWORD is not set: skipping owner bootstrap.");
            } else {
                createUser(cfg.getAdminUsername(), cfg.getAdminPassword(), "System Owner", cfg.getAdminEmail(),
                        RoleName.OWNER);
                log.info("Created bootstrap owner '{}'", cfg.getAdminUsername());
            }
        }
        if (cfg.isDemoUsers()) {
            createDemoUsers(cfg.getDemoPassword());
        }
    }

    private void createDemoUsers(String password) {
        if (!StringUtils.hasText(password) || password.length() < 8) {
            log.warn("APP_DEMO_USERS=true but APP_DEMO_PASSWORD is missing or shorter than 8 characters: skipping demo users.");
            return;
        }
        createIfAbsent("principal", password, "Dr. Meera Iyer", RoleName.PRINCIPAL);
        createIfAbsent("accountant", password, "Suresh Gupta", RoleName.ACCOUNTANT);
        createIfAbsent("librarian", password, "Kavita Nair", RoleName.LIBRARIAN);

        User teacherUser = createIfAbsent("teacher", password, "Anita Verma", RoleName.TEACHER);
        employeeRepository.findAll().stream()
                .filter(e -> "EMP-0001".equals(e.getEmployeeCode()) && e.getUser() == null)
                .findFirst()
                .ifPresent(e -> linkEmployee(e, teacherUser));

        employeeRepository.findAll().stream()
                .filter(e -> e.getEmployeeType() == com.school.entity.enums.EmployeeType.NON_TEACHING && e.getUser() == null)
                .findFirst()
                .ifPresent(e -> linkEmployee(e, createIfAbsent("employee", password, e.getFullName(), RoleName.EMPLOYEE)));

        studentRepository.findAll().stream().filter(s -> s.getUser() == null).findFirst().ifPresent(student -> {
            User studentUser = createIfAbsent("student", password, student.getFullName(), RoleName.STUDENT);
            if (studentUser != null) {
                linkStudent(student, studentUser);
            }
            Parent parent = student.getParent();
            if (parent != null && parent.getUser() == null) {
                User parentUser = createIfAbsent("parent", password, parent.getDisplayName(), RoleName.PARENT);
                if (parentUser != null) {
                    parent.setUser(parentUser);
                    parentRepository.save(parent);
                }
            }
        });
        log.info("Demo users are enabled (principal, teacher, accountant, librarian, employee, student, parent).");
    }

    private void linkEmployee(Employee employee, User user) {
        if (user != null) {
            employee.setUser(user);
            employeeRepository.save(employee);
        }
    }

    private void linkStudent(Student student, User user) {
        student.setUser(user);
        studentRepository.save(student);
    }

    private User createIfAbsent(String username, String password, String fullName, RoleName role) {
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return null;
        }
        return createUser(username, password, fullName, null, role);
    }

    private User createUser(String username, String password, String fullName, String email, RoleName roleName) {
        Role role = roleRepository.findByName(roleName.authority())
                .orElseThrow(() -> new IllegalStateException("Missing role " + roleName));
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setFullName(fullName);
        user.setEmail(StringUtils.hasText(email) ? email : null);
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }
}
