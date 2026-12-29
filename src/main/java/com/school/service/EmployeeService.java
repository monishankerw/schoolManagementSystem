package com.school.service;

import com.school.dto.EmployeeForm;
import com.school.entity.Employee;
import com.school.entity.Section;
import com.school.entity.Teacher;
import com.school.entity.Timetable;
import com.school.entity.User;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.mapper.EmployeeMapper;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.repository.SectionRepository;
import com.school.repository.TeacherRepository;
import com.school.repository.TimetableRepository;
import com.school.utility.ReferenceGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Employee (teaching and non-teaching staff) records, teacher details and staff login accounts. */
@Service
public class EmployeeService {

    /** Roles a staff login may be created with. Teaching staff always get TEACHER. */
    public static final Set<RoleName> STAFF_LOGIN_ROLES = EnumSet.of(RoleName.TEACHER, RoleName.ACCOUNTANT,
            RoleName.LIBRARIAN, RoleName.EMPLOYEE);

    private final EmployeeRepository employeeRepository;
    private final TeacherRepository teacherRepository;
    private final SectionRepository sectionRepository;
    private final TimetableRepository timetableRepository;
    private final SalaryPaymentRepository salaryPaymentRepository;
    private final UserService userService;
    private final EmployeeMapper mapper;
    private final AuditService auditService;

    public EmployeeService(EmployeeRepository employeeRepository, TeacherRepository teacherRepository,
                           SectionRepository sectionRepository, TimetableRepository timetableRepository,
                           SalaryPaymentRepository salaryPaymentRepository, UserService userService,
                           EmployeeMapper mapper, AuditService auditService) {
        this.employeeRepository = employeeRepository;
        this.teacherRepository = teacherRepository;
        this.sectionRepository = sectionRepository;
        this.timetableRepository = timetableRepository;
        this.salaryPaymentRepository = salaryPaymentRepository;
        this.userService = userService;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    // ---------- Reads ----------

    @Transactional(readOnly = true)
    public Page<Employee> search(String q, EmployeeType type, EmployeeStatus status, Pageable pageable) {
        return employeeRepository.search(q, type, status, pageable);
    }

    @Transactional(readOnly = true)
    public List<Employee> activeEmployees() {
        return employeeRepository.findByStatusOrderByFirstNameAsc(EmployeeStatus.ACTIVE);
    }

    /** Employee with its (optional) login account loaded. */
    @Transactional(readOnly = true)
    public Employee get(Long id) {
        return employeeRepository.findWithUserById(id).orElseThrow(() -> new ResourceNotFoundException("Employee", id));
    }

    @Transactional(readOnly = true)
    public Teacher teacherOf(Long employeeId) {
        return teacherRepository.findByEmployeeId(employeeId).orElse(null);
    }

    @Transactional(readOnly = true)
    public EmployeeForm formFor(Long id) {
        return mapper.toForm(get(id), teacherOf(id));
    }

    @Transactional(readOnly = true)
    public Page<Teacher> searchTeachers(String q, Pageable pageable) {
        return teacherRepository.search(q, pageable);
    }

    @Transactional(readOnly = true)
    public Teacher getTeacher(Long teacherId) {
        return teacherRepository.findWithEmployeeById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher", teacherId));
    }

    @Transactional(readOnly = true)
    public List<Section> classTeacherSections(Long teacherId) {
        return sectionRepository.findByClassTeacherId(teacherId);
    }

    @Transactional(readOnly = true)
    public List<Timetable> timetableOf(Long teacherId) {
        return timetableRepository.findByTeacher(teacherId);
    }

    // ---------- Writes ----------

    @Transactional
    public Employee create(EmployeeForm form) {
        Employee employee = new Employee();
        employee.setEmployeeCode(resolveCode(form.getEmployeeCode(), null));
        checkEmail(form.getEmail(), null);
        mapper.updateEmployee(form, employee);
        Employee saved = employeeRepository.save(employee);
        if (form.isTeacher()) {
            Teacher teacher = new Teacher();
            teacher.setEmployee(saved);
            mapper.updateTeacher(form, teacher);
            teacherRepository.save(teacher);
        }
        auditService.log("CREATE", "Employee", saved.getId(), "Added " + saved.getFullName() + " ("
                + saved.getEmployeeCode() + ", " + saved.getEmployeeType() + ")");
        return saved;
    }

    @Transactional
    public Employee update(Long id, EmployeeForm form) {
        Employee employee = get(id);
        String code = StringUtils.hasText(form.getEmployeeCode()) ? resolveCode(form.getEmployeeCode(), id)
                : employee.getEmployeeCode();
        checkEmail(form.getEmail(), id);
        Teacher teacher = teacherOf(id);

        if (form.isTeacher()) {
            if (teacher == null) {
                teacher = new Teacher();
                teacher.setEmployee(employee);
            }
            mapper.updateTeacher(form, teacher);
            teacherRepository.save(teacher);
        } else if (teacher != null) {
            if (sectionRepository.existsByClassTeacherId(teacher.getId())
                    || timetableRepository.existsByTeacherId(teacher.getId())) {
                throw new BusinessException(employee.getFullName() + " is a class teacher or has timetable periods. "
                        + "Reassign those before changing the employee type to non-teaching.");
            }
            teacherRepository.delete(teacher);
        }
        employee.setEmployeeCode(code);
        mapper.updateEmployee(form, employee);
        auditService.log("UPDATE", "Employee", id, "Updated " + employee.getFullName() + " (" + code + ")");
        return employee;
    }

    @Transactional
    public void delete(Long id) {
        Employee employee = get(id);
        if (salaryPaymentRepository.existsByEmployeeId(id)) {
            throw new BusinessException("Employee has salary payment records and cannot be deleted. "
                    + "Change the status to Resigned or Terminated instead.");
        }
        Teacher teacher = teacherOf(id);
        if (teacher != null) {
            if (sectionRepository.existsByClassTeacherId(teacher.getId())
                    || timetableRepository.existsByTeacherId(teacher.getId())) {
                throw new BusinessException(employee.getFullName() + " is a class teacher or has timetable periods. "
                        + "Reassign those first, or change the status instead.");
            }
            teacherRepository.delete(teacher);
        }
        employeeRepository.delete(employee);
        employeeRepository.flush();
        auditService.log("DELETE", "Employee", id, "Deleted " + employee.getFullName() + " ("
                + employee.getEmployeeCode() + ")");
    }

    /**
     * Creates a login for the employee with a temporary password. Teaching staff always get the TEACHER role;
     * non-teaching staff get the requested role (ACCOUNTANT, LIBRARIAN or TEACHER).
     * @return the temporary password, to be shown once to the owner
     */
    @Transactional
    public String createLoginAccount(Long employeeId, RoleName requestedRole) {
        String password = ReferenceGenerator.randomPassword(10);
        createLoginAccount(employeeId, requestedRole, null, password);
        return password;
    }

    /** Same with a chosen username (null: made from the employee code) and password. */
    @Transactional
    public User createLoginAccount(Long employeeId, RoleName requestedRole, String username, String password) {
        Employee employee = get(employeeId);
        if (employee.getUser() != null) {
            throw new BusinessException(employee.getFullName() + " already has a login (" + employee.getUser().getUsername() + ").");
        }
        if (employee.getStatus() != EmployeeStatus.ACTIVE) {
            throw new BusinessException("Logins can only be created for active employees.");
        }
        RoleName role;
        if (employee.getEmployeeType() == EmployeeType.TEACHING) {
            role = RoleName.TEACHER;
        } else {
            if (requestedRole == null || !STAFF_LOGIN_ROLES.contains(requestedRole)) {
                throw new BusinessException("Choose a role for the login: Employee, Accountant, Librarian or Teacher.");
            }
            role = requestedRole;
        }
        User user = StringUtils.hasText(username)
                ? userService.createLinkedAccountNamed(username, employee.getFullName(), employee.getEmail(), role, password)
                : userService.createLinkedAccount(employee.getEmployeeCode().toLowerCase(), employee.getFullName(),
                        employee.getEmail(), role, password);
        employee.setUser(user);
        auditService.log("UPDATE", "Employee", employeeId, "Created login " + user.getUsername() + " (" + role + ")");
        return user;
    }

    private String resolveCode(String requested, Long employeeId) {
        if (StringUtils.hasText(requested)) {
            String code = requested.trim().toUpperCase();
            boolean taken = employeeId == null ? employeeRepository.existsByEmployeeCodeIgnoreCase(code)
                    : employeeRepository.existsByEmployeeCodeIgnoreCaseAndIdNot(code, employeeId);
            if (taken) {
                throw new DuplicateResourceException("Employee code " + code + " already exists.");
            }
            return code;
        }
        Long max = employeeRepository.findMaxId();
        long next = (max == null ? 0 : max) + 1;
        String candidate = ReferenceGenerator.employeeCode(next);
        while (employeeRepository.existsByEmployeeCodeIgnoreCase(candidate)) {
            candidate = ReferenceGenerator.employeeCode(++next);
        }
        return candidate;
    }

    private void checkEmail(String email, Long employeeId) {
        if (!StringUtils.hasText(email)) {
            return;
        }
        String e = email.trim();
        boolean taken = employeeId == null ? employeeRepository.existsByEmailIgnoreCase(e)
                : employeeRepository.existsByEmailIgnoreCaseAndIdNot(e, employeeId);
        if (taken) {
            throw new DuplicateResourceException("Email " + e + " is already used by another employee.");
        }
    }
}
