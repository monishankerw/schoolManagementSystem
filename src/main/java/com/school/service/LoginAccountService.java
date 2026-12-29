package com.school.service;

import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.List;
import org.springframework.util.StringUtils;
import com.school.entity.enums.EmployeeStatus;
import com.school.dto.RegisterEmployeeForm;
import com.school.dto.RegisterOfficeForm;
import com.school.dto.RegisterParentForm;
import com.school.dto.RegisterStudentForm;
import com.school.entity.Parent;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.RoleName;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.EmployeeRepository;
import com.school.repository.ParentRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.utility.ReferenceGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Logins for people the school already has on record. The owner picks the person, so every student, parent and
 * employee login is linked to its record and gets the role that belongs to it.
 */
@Service
@PreAuthorize("hasRole('OWNER')")
public class LoginAccountService {

    public enum PersonType { STUDENT, PARENT, EMPLOYEE }

    /** A person without a login. A class with getters because JSP pages read it. */
    public static class Person {
        private final Long id;
        private final String name;
        private final String reference;
        private final String detail;
        private final boolean chooseRole;

        Person(Long id, String name, String reference, String detail, boolean chooseRole) {
            this.id = id;
            this.name = name;
            this.reference = reference;
            this.detail = detail;
            this.chooseRole = chooseRole;
        }

        public Long getId() { return id; }
        public String getName() { return name; }
        public String getReference() { return reference; }
        public String getDetail() { return detail; }
        /** Non-teaching staff: the owner picks the role. */
        public boolean isChooseRole() { return chooseRole; }
    }

    /** Shown once to the owner; only the hash is stored. The password is null when the owner chose it. */
    public record NewLogin(String username, String temporaryPassword) {
    }

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employeeService;
    private final StudentService studentService;
    private final UserService userService;
    private final UserRepository userRepository;

    public LoginAccountService(StudentRepository studentRepository, ParentRepository parentRepository,
                               EmployeeRepository employeeRepository, EmployeeService employeeService,
                               StudentService studentService, UserService userService, UserRepository userRepository) {
        this.userRepository = userRepository;
        this.studentService = studentService;
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.employeeRepository = employeeRepository;
        this.employeeService = employeeService;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public Page<Person> withoutLogin(PersonType type, String q, Pageable pageable) {
        return switch (type) {
            case STUDENT -> studentRepository.findWithoutLogin(q, pageable).map(s ->
                    new Person(s.getId(), s.getFullName(), s.getAdmissionNo(), s.getSection().getDisplayName(), false));
            case PARENT -> parents(q, pageable);
            case EMPLOYEE -> employeeRepository.findWithoutLogin(q, pageable).map(e ->
                    new Person(e.getId(), e.getFullName(), e.getEmployeeCode(), e.getDesignation(),
                            e.getEmployeeType() != EmployeeType.TEACHING));
        };
    }

    private Page<Person> parents(String q, Pageable pageable) {
        Page<Parent> page = parentRepository.findWithoutLogin(q, pageable);
        Map<Long, String> children = page.isEmpty() ? Map.of()
                : studentRepository.findActiveByParentIds(page.map(Parent::getId).getContent()).stream()
                .collect(Collectors.groupingBy(s -> s.getParent().getId(), Collectors.mapping(
                        s -> s.getFullName() + " (" + s.getSection().getDisplayName() + ")", Collectors.joining(", "))));
        return page.map(p -> new Person(p.getId(), p.getDisplayName(), p.getPrimaryPhone(),
                children.getOrDefault(p.getId(), ""), false));
    }

    @Transactional
    public NewLogin create(PersonType type, Long id, RoleName employeeRole) {
        return switch (type) {
            case STUDENT -> forStudent(id);
            case PARENT -> forParent(id);
            case EMPLOYEE -> forEmployee(id, employeeRole);
        };
    }

    // ---------- Registration: person and login saved together, or not at all ----------

    /** Admits the student and creates the login; optionally also the parent's, unless the family already has one. */
    @Transactional
    public List<NewLogin> registerStudent(RegisterStudentForm form) {
        form.setStatus(StudentStatus.ACTIVE);
        Student student = studentService.admit(form);
        List<NewLogin> logins = new ArrayList<>();
        logins.add(login(form.getUsername(), form.getPassword(), student.getAdmissionNo(), student.getFullName(),
                student.getEmail(), RoleName.STUDENT, student::setUser));
        userService.mailStudentLogin(student);
        if (form.isParentLogin() && student.getParent().getUser() == null) {
            logins.add(parentLogin(student.getParent(), null, null));
        }
        return logins;
    }

    /** Registers the parent of an admitted student. A parent already on record is used when the mobile matches. */
    @Transactional
    public NewLogin registerParent(RegisterParentForm form) {
        Student child = studentRepository.findByAdmissionNoForUpdate(form.getChildAdmissionNo().trim())
                .filter(s -> s.getStatus() == StudentStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("No active student has admission number "
                        + form.getChildAdmissionNo().trim() + "."));
        String phone = form.getParentPhone().trim();
        Parent parent = child.getParent();
        if (parent != null && !phone.equals(parent.getPrimaryPhone())) {
            throw new BusinessException(child.getFullName() + " already has a parent on record with another mobile number. "
                    + "Correct it on the student's edit page first.");
        }
        if (parent == null) {
            parent = parentRepository.findFirstByPrimaryPhone(phone).orElseGet(Parent::new);
        }
        requireNoLogin(parent.getUser(), parent.getDisplayName());
        parent.setFatherName(keepOr(form.getFatherName(), parent.getFatherName()));
        parent.setMotherName(keepOr(form.getMotherName(), parent.getMotherName()));
        parent.setGuardianName(keepOr(form.getGuardianName(), parent.getGuardianName()));
        parent.setEmail(keepOr(form.getParentEmail(), parent.getEmail()));
        parent.setPrimaryPhone(phone);
        parent = parentRepository.save(parent);
        child.setParent(parent);
        return parentLogin(parent, form.getUsername(), form.getPassword());
    }

    @Transactional
    public NewLogin registerEmployee(RegisterEmployeeForm form) {
        form.setStatus(EmployeeStatus.ACTIVE);
        Long id = employeeService.create(form).getId();
        boolean chosen = StringUtils.hasText(form.getPassword());
        String password = chosen ? form.getPassword() : ReferenceGenerator.randomPassword(10);
        User user = employeeService.createLoginAccount(id, form.getLoginRole(), form.getUsername(), password);
        return new NewLogin(user.getUsername(), chosen ? null : password);
    }

    /** Principal or owner. Every other role belongs to a person's record and is registered with it. */
    @Transactional
    public NewLogin registerOffice(RegisterOfficeForm form, RoleName role) {
        if (role != RoleName.PRINCIPAL && role != RoleName.OWNER) {
            throw new BusinessException("Choose Principal or Owner.");
        }
        String email = StringUtils.hasText(form.getEmail()) ? form.getEmail().trim() : null;
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("Email '" + email + "' is already used by another account.");
        }
        return login(form.getUsername(), form.getPassword(), null, form.getFullName().trim(), email, role, user -> { });
    }

    private NewLogin parentLogin(Parent parent, String username, String password) {
        return login(username, password, "p" + parent.getPrimaryPhone(), parent.getDisplayName(), parent.getEmail(),
                RoleName.PARENT, parent::setUser);
    }

    private NewLogin login(String username, String password, String preferred, String fullName, String email,
                           RoleName role, Consumer<User> link) {
        boolean chosen = StringUtils.hasText(password);
        String secret = chosen ? password : ReferenceGenerator.randomPassword(10);
        User user = StringUtils.hasText(username)
                ? userService.createLinkedAccountNamed(username, fullName, email, role, secret)
                : userService.createLinkedAccount(preferred, fullName, email, role, secret);
        link.accept(user);
        return new NewLogin(user.getUsername(), chosen ? null : secret);
    }

    private static String keepOr(String entered, String existing) {
        return StringUtils.hasText(entered) ? entered.trim() : existing;
    }

    private NewLogin forStudent(Long id) {
        Student student = studentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", id));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw new BusinessException("Logins can only be created for active students.");
        }
        requireNoLogin(student.getUser(), student.getFullName());
        NewLogin login = login(null, null, student.getAdmissionNo(), student.getFullName(), student.getEmail(), RoleName.STUDENT,
                student::setUser);
        userService.mailStudentLogin(student);
        return login;
    }

    private NewLogin forParent(Long id) {
        Parent parent = parentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Parent", id));
        requireNoLogin(parent.getUser(), parent.getDisplayName());
        return parentLogin(parent, null, null);
    }

    private NewLogin forEmployee(Long id, RoleName role) {
        String password = employeeService.createLoginAccount(id, role);
        return new NewLogin(employeeService.get(id).getUser().getUsername(), password);
    }

    private static void requireNoLogin(User user, String name) {
        if (user != null) {
            throw new BusinessException(name + " already has a login (" + user.getUsername() + ").");
        }
    }
}
