package com.school.service;

import com.school.config.AppProperties;
import com.school.dto.AccountRequestForm;
import com.school.dto.EmployeeForm;
import com.school.entity.Employee;
import com.school.entity.Parent;
import com.school.entity.RegistrationRequest;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.RequestStatus;
import com.school.entity.enums.RoleName;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.EmployeeRepository;
import com.school.repository.RegistrationRequestRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.security.CurrentUserService;
import com.school.security.PasswordPolicy;
import com.school.security.RateLimiter;
import com.school.service.LoginAccountService.PersonType;
import com.school.utility.ReferenceGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Self-registration with approval. Anyone may ask; only the owner turns a request into a login.
 *
 * <p>The visitor is never told whether an admission number or mobile number exists. The owner sees how the
 * request compares with the school's records, and a student or parent request that does not match cannot be approved,
 * so nobody gets to see a child's data by typing an admission number.</p>
 */
@Service
public class RegistrationRequestService {

    static final int MAX_PENDING = 500;

    /** What the records say about a request. */
    private record Match(String text, boolean approvable, Student student, Employee employee, boolean chooseRole) {
        static Match no(String text) {
            return new Match(text, false, null, null, false);
        }
    }

    /** A request as the owner sees it. A class with getters because JSP pages read it. */
    public static class Row {
        private final RegistrationRequest request;
        private final Match match;

        Row(RegistrationRequest request, Match match) {
            this.request = request;
            this.match = match;
        }

        public RegistrationRequest getRequest() { return request; }
        public String getMatch() { return match.text(); }
        public boolean isApprovable() { return match.approvable(); }
        public boolean isChooseRole() { return match.chooseRole(); }
    }

    private final RegistrationRequestRepository requests;
    private final StudentRepository studentRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final EmployeeService employeeService;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrentUserService currentUserService;
    private final AppProperties properties;

    public RegistrationRequestService(RegistrationRequestRepository requests, StudentRepository studentRepository,
                                      EmployeeRepository employeeRepository, UserRepository userRepository,
                                      UserService userService, EmployeeService employeeService,
                                      PasswordEncoder passwordEncoder, RateLimiter rateLimiter,
                                      NotificationService notificationService, AuditService auditService,
                                      CurrentUserService currentUserService, AppProperties properties) {
        this.requests = requests;
        this.studentRepository = studentRepository;
        this.employeeRepository = employeeRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.employeeService = employeeService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currentUserService = currentUserService;
        this.properties = properties;
    }

    public boolean isEnabled() {
        return properties.getRegistration().isRequestsEnabled();
    }

    // ---------- Visitor ----------

    @Transactional
    public void submit(AccountRequestForm form, String clientIp) {
        if (!isEnabled()) {
            throw new BusinessException("Online registration is closed. Please contact the office.");
        }
        rateLimiter.check("regrequest:ip:" + clientIp, 10, Duration.ofHours(1),
                "Too many requests. Please try again later or contact the office.");
        PasswordPolicy.require(form.getPassword());
        String username = form.getUsername().trim();
        if (userRepository.existsByUsernameIgnoreCase(username)
                || requests.existsByUsernameIgnoreCaseAndStatus(username, RequestStatus.PENDING)) {
            throw new BusinessException("Username '" + username + "' is already taken. Choose another one.");
        }
        if (requests.countByStatus(RequestStatus.PENDING) >= MAX_PENDING) {
            throw new BusinessException("There are too many open requests. Please contact the office.");
        }
        PersonType type = form.getPersonType();
        RegistrationRequest r = new RegistrationRequest();
        r.setPersonType(type);
        r.setFirstName(form.getFirstName().trim());
        r.setLastName(trim(form.getLastName()));
        r.setPhone(form.getPhone().trim());
        r.setEmail(trim(form.getEmail()));
        r.setUsername(username);
        r.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        // Only what this type needs: fields hidden on the page are ignored.
        if (type == PersonType.EMPLOYEE) {
            r.setGender(form.getGender());
            r.setDesignation(trim(form.getDesignation()));
        } else {
            r.setAdmissionNo(trim(form.getAdmissionNo()));
        }
        if (type == PersonType.STUDENT) {
            r.setDateOfBirth(form.getDateOfBirth());
        }
        requests.save(r);
        notificationService.notifyRoles("New registration request", r.getFullName() + " asks for a "
                + type.name().toLowerCase(Locale.ROOT) + " account.", "/users/requests", RoleName.OWNER);
    }

    // ---------- Owner ----------

    @PreAuthorize("hasRole('OWNER')")
    @Transactional(readOnly = true)
    public long pendingCount() {
        return requests.countByStatus(RequestStatus.PENDING);
    }

    @PreAuthorize("hasRole('OWNER')")
    @Transactional(readOnly = true)
    public Page<Row> pending(Pageable pageable) {
        Page<RegistrationRequest> page = requests.findByStatusOrderByIdAsc(RequestStatus.PENDING, pageable);
        List<String> admissionNos = page.stream().map(RegistrationRequest::getAdmissionNo).filter(Objects::nonNull)
                .distinct().toList();
        List<String> phones = page.stream().filter(r -> r.getPersonType() == PersonType.EMPLOYEE)
                .map(RegistrationRequest::getPhone).distinct().toList();
        Map<String, Student> students = admissionNos.isEmpty() ? Map.of()
                : studentRepository.findWithFamilyByAdmissionNos(admissionNos).stream()
                .collect(Collectors.toMap(s -> key(s.getAdmissionNo()), Function.identity(), (a, b) -> a));
        Map<String, List<Employee>> employees = phones.isEmpty() ? Map.of()
                : employeeRepository.findByPhoneIn(phones).stream().collect(Collectors.groupingBy(Employee::getPhone));
        return page.map(r -> new Row(r, r.getPersonType() == PersonType.EMPLOYEE
                ? matchEmployee(employees.getOrDefault(r.getPhone(), List.of()))
                : matchFamily(r, students.get(key(r.getAdmissionNo())))));
    }

    /** Creates the login with the username and password the person chose, linked to the person's record. */
    @PreAuthorize("hasRole('OWNER')")
    @Transactional
    public String approve(Long id, RoleName employeeRole) {
        RegistrationRequest r = open(id);
        Match match = r.getPersonType() == PersonType.EMPLOYEE
                ? matchEmployee(employeeRepository.findByPhoneIn(List.of(r.getPhone())))
                : matchFamily(r, studentRepository.findByAdmissionNoForUpdate(r.getAdmissionNo()).orElse(null));
        if (!match.approvable()) {
            throw new BusinessException("Cannot approve " + r.getFullName() + ": " + match.text());
        }
        // The account starts with a random password that is replaced at once by the hash of the person's own.
        String placeholder = ReferenceGenerator.randomPassword(16);
        User user = switch (r.getPersonType()) {
            case STUDENT -> {
                Student s = match.student();
                User u = userService.createLinkedAccountNamed(r.getUsername(), s.getFullName(), r.getEmail(),
                        RoleName.STUDENT, placeholder);
                s.setUser(u);
                yield u;
            }
            case PARENT -> {
                Parent p = match.student().getParent();
                User u = userService.createLinkedAccountNamed(r.getUsername(), p.getDisplayName(), r.getEmail(),
                        RoleName.PARENT, placeholder);
                p.setUser(u);
                yield u;
            }
            case EMPLOYEE -> {
                Long employeeId = match.employee() != null ? match.employee().getId() : addEmployee(r, employeeRole);
                yield employeeService.createLoginAccount(employeeId, employeeRole, r.getUsername(), placeholder);
            }
        };
        user.setPassword(r.getPasswordHash());
        user.setMustChangePassword(false);
        decide(r, RequestStatus.APPROVED);
        return user.getUsername();
    }

    @PreAuthorize("hasRole('OWNER')")
    @Transactional
    public void reject(Long id) {
        decide(open(id), RequestStatus.REJECTED);
    }

    private RegistrationRequest open(Long id) {
        RegistrationRequest r = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registration request", id));
        if (r.getStatus() != RequestStatus.PENDING) {
            throw new BusinessException("This request was already " + r.getStatus().name().toLowerCase(Locale.ROOT) + ".");
        }
        return r;
    }

    private void decide(RegistrationRequest r, RequestStatus status) {
        r.setStatus(status);
        r.setPasswordHash(null);
        r.setDecidedBy(currentUserService.username());
        r.setDecidedAt(LocalDateTime.now());
        auditService.log(status == RequestStatus.APPROVED ? "APPROVE" : "REJECT", "RegistrationRequest", r.getId(),
                r.getPersonType() + " " + r.getFullName() + " (username " + r.getUsername() + ")");
    }

    private Long addEmployee(RegistrationRequest r, RoleName role) {
        if (role == null) {
            throw new BusinessException("Choose a role for " + r.getFullName() + ".");
        }
        EmployeeForm form = new EmployeeForm();
        form.setFirstName(r.getFirstName());
        form.setLastName(r.getLastName());
        form.setGender(r.getGender());
        form.setPhone(r.getPhone());
        form.setEmail(r.getEmail());
        form.setDesignation(r.getDesignation());
        form.setEmployeeType(role == RoleName.TEACHER ? EmployeeType.TEACHING : EmployeeType.NON_TEACHING);
        form.setJoiningDate(LocalDate.now());
        form.setStatus(EmployeeStatus.ACTIVE);
        return employeeService.create(form).getId();
    }

    private static Match matchFamily(RegistrationRequest r, Student s) {
        if (s == null) {
            return Match.no("No student has this admission number. Admit the student first.");
        }
        String who = s.getFullName() + " (" + s.getSection().getDisplayName() + ")";
        if (s.getStatus() != StudentStatus.ACTIVE) {
            return Match.no(who + " is not an active student.");
        }
        if (r.getPersonType() == PersonType.STUDENT) {
            if (!Objects.equals(s.getDateOfBirth(), r.getDateOfBirth())) {
                return Match.no("Date of birth does not match " + who + ".");
            }
            return s.getUser() != null ? Match.no(who + " already has a login.")
                    : new Match("Matches " + who + ".", true, s, null, false);
        }
        Parent p = s.getParent();
        if (p == null) {
            return Match.no(who + " has no parent on record. Use Register > Parent.");
        }
        if (!r.getPhone().equals(p.getPrimaryPhone()) && !r.getPhone().equals(p.getSecondaryPhone())) {
            return Match.no("Mobile number does not match the parent of " + who + ".");
        }
        return p.getUser() != null ? Match.no("The parent of " + who + " already has a login.")
                : new Match("Matches " + p.getDisplayName() + ", parent of " + who + ".", true, s, null, false);
    }

    private static Match matchEmployee(List<Employee> samePhone) {
        if (samePhone.isEmpty()) {
            return new Match("Not on record. Approving adds a new employee.", true, null, null, true);
        }
        if (samePhone.size() > 1) {
            return Match.no("Several employees have this mobile number. Use Create login and pick the person.");
        }
        Employee e = samePhone.get(0);
        String who = e.getFullName() + " (" + e.getEmployeeCode() + ", " + e.getDesignation() + ")";
        if (e.getStatus() != EmployeeStatus.ACTIVE) {
            return Match.no(who + " is not an active employee.");
        }
        return e.getUser() != null ? Match.no(who + " already has a login.")
                : new Match("Mobile matches " + who + ".", true, null, e, e.getEmployeeType() != EmployeeType.TEACHING);
    }

    private static String key(String admissionNo) {
        return admissionNo == null ? "" : admissionNo.toLowerCase(Locale.ROOT);
    }

    private static String trim(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
