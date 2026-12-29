package com.school.service;

import com.school.email.EmailEvents;
import com.school.dto.StudentForm;
import com.school.entity.AcademicYear;
import com.school.entity.Admission;
import com.school.entity.Parent;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.AdmissionStatus;
import com.school.entity.enums.RoleName;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.mapper.StudentMapper;
import com.school.repository.AdmissionRepository;
import com.school.repository.FeePaymentRepository;
import com.school.repository.ParentRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import com.school.entity.enums.AttendanceStatus;
import java.util.EnumSet;
import com.school.utility.ReferenceGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Student admission, profile management and portal account creation. */
@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final SectionRepository sectionRepository;
    private final AdmissionRepository admissionRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final AcademicYearService academicYearService;
    private final UserService userService;
    private final StudentMapper mapper;
    private final AuditService auditService;
    private final StudentAttendanceRepository attendanceRepository;
    private final EmailEvents emailEvents;

    public StudentService(StudentRepository studentRepository, ParentRepository parentRepository,
                          SectionRepository sectionRepository, AdmissionRepository admissionRepository,
                          FeePaymentRepository feePaymentRepository, AcademicYearService academicYearService,
                          UserService userService, StudentMapper mapper, AuditService auditService,
                          StudentAttendanceRepository attendanceRepository, EmailEvents emailEvents) {
        this.emailEvents = emailEvents;
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.sectionRepository = sectionRepository;
        this.admissionRepository = admissionRepository;
        this.feePaymentRepository = feePaymentRepository;
        this.academicYearService = academicYearService;
        this.userService = userService;
        this.mapper = mapper;
        this.auditService = auditService;
        this.attendanceRepository = attendanceRepository;
    }

    /** Attendance percentage (present, late and half-day count as attended) for a date range; null if none marked. */
    @Transactional(readOnly = true)
    public Double attendancePercent(Long studentId, LocalDate from, LocalDate to) {
        long total = attendanceRepository.countByStudentAndRange(studentId, from, to);
        if (total == 0) {
            return null;
        }
        long attended = attendanceRepository.countByStudentAndStatuses(studentId,
                EnumSet.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE, AttendanceStatus.HALF_DAY), from, to);
        return Math.round(attended * 1000.0 / total) / 10.0;
    }

    @Transactional(readOnly = true)
    public Page<Student> search(String q, Long classId, Long sectionId, StudentStatus status, Pageable pageable) {
        return studentRepository.search(q, classId, sectionId, status, pageable);
    }

    @Transactional(readOnly = true)
    public Student get(Long id) {
        return studentRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Student", id));
    }

    @Transactional(readOnly = true)
    public Admission admissionOf(Long studentId) {
        return admissionRepository.findByStudentId(studentId).orElse(null);
    }

    @Transactional(readOnly = true)
    public StudentForm formFor(Long id) {
        return mapper.toForm(get(id), admissionOf(id));
    }

    @Transactional(readOnly = true)
    public List<Student> activeBySection(Long sectionId) {
        return studentRepository.findActiveBySection(sectionId);
    }

    @Transactional(readOnly = true)
    public List<Student> recentAdmissions() {
        return studentRepository.findTop5ByOrderByCreatedAtDesc();
    }

    @Transactional
    public Student admit(StudentForm form) {
        AcademicYear year = academicYearService.requireCurrent();
        Section section = loadSection(form.getSectionId());
        long enrolled = studentRepository.countBySectionIdAndStatus(section.getId(), StudentStatus.ACTIVE);
        if (enrolled >= section.getCapacity()) {
            throw new BusinessException("Section " + section.getDisplayName() + " is full (capacity "
                    + section.getCapacity() + ").");
        }

        Student student = new Student();
        student.setAdmissionNo(resolveAdmissionNo(form.getAdmissionNo(), form.getAdmissionDate()));
        mapper.updateStudent(form, student);
        student.setSection(section);
        student.setRollNumber(resolveRollNumber(section.getId(), form.getRollNumber(), null));
        student.setParent(resolveParent(form, null));
        Student saved = studentRepository.save(student);

        Admission admission = new Admission();
        admission.setStudent(saved);
        admission.setAcademicYear(year);
        admission.setSchoolClass(section.getSchoolClass());
        admission.setAdmissionDate(form.getAdmissionDate());
        admission.setStatus(AdmissionStatus.APPROVED);
        admission.setApplicationNo(ReferenceGenerator.applicationNo(form.getAdmissionDate().getYear(), saved.getId()));
        admission.setPreviousSchool(form.getPreviousSchool());
        admission.setRemarks(form.getRemarks());
        admissionRepository.save(admission);

        emailEvents.admissionConfirmed(saved);
        auditService.log("CREATE", "Student", saved.getId(), "Admitted " + saved.getFullName() + " ("
                + saved.getAdmissionNo() + ") to " + section.getDisplayName());
        return saved;
    }

    @Transactional
    public Student update(Long id, StudentForm form) {
        Student student = get(id);
        Section section = loadSection(form.getSectionId());
        if (!Objects.equals(student.getSection().getId(), section.getId())
                && studentRepository.countBySectionIdAndStatus(section.getId(), StudentStatus.ACTIVE) >= section.getCapacity()) {
            throw new BusinessException("Section " + section.getDisplayName() + " is full.");
        }
        mapper.updateStudent(form, student);
        student.setSection(section);
        student.setRollNumber(resolveRollNumber(section.getId(), form.getRollNumber(), id));
        student.setParent(resolveParent(form, student.getParent()));

        Admission admission = admissionOf(id);
        if (admission != null) {
            admission.setPreviousSchool(form.getPreviousSchool());
            admission.setRemarks(form.getRemarks());
        }
        auditService.log("UPDATE", "Student", id, "Updated " + student.getFullName());
        return student;
    }

    @Transactional
    public void delete(Long id) {
        Student student = get(id);
        if (feePaymentRepository.existsByStudentId(id)) {
            throw new BusinessException("Student has fee payment records and cannot be deleted. "
                    + "Change the status to Inactive or Transferred instead.");
        }
        studentRepository.delete(student);
        studentRepository.flush();
        auditService.log("DELETE", "Student", id, "Deleted " + student.getFullName() + " (" + student.getAdmissionNo() + ")");
    }

    /**
     * Creates student and parent logins (if missing) with temporary passwords.
     * @return username to temporary password, to be shown once to the owner
     */
    @Transactional
    public Map<String, String> createPortalAccounts(Long id) {
        Student student = get(id);
        Map<String, String> created = new LinkedHashMap<>();
        if (student.getUser() == null) {
            String pwd = ReferenceGenerator.randomPassword(10);
            User u = userService.createLinkedAccount(student.getAdmissionNo(), student.getFullName(),
                    student.getEmail(), RoleName.STUDENT, pwd);
            student.setUser(u);
            userService.mailStudentLogin(student);
            created.put(u.getUsername(), pwd);
        }
        Parent parent = student.getParent();
        if (parent != null && parent.getUser() == null) {
            String pwd = ReferenceGenerator.randomPassword(10);
            User u = userService.createLinkedAccount("p" + parent.getPrimaryPhone(), parent.getDisplayName(),
                    parent.getEmail(), RoleName.PARENT, pwd);
            parent.setUser(u);
            created.put(u.getUsername(), pwd);
        }
        if (created.isEmpty()) {
            throw new BusinessException("Portal accounts already exist for this student and parent.");
        }
        return created;
    }

    private Section loadSection(Long sectionId) {
        return sectionRepository.findWithDetailsById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section", sectionId));
    }

    private String resolveAdmissionNo(String requested, LocalDate admissionDate) {
        if (StringUtils.hasText(requested)) {
            String no = requested.trim().toUpperCase();
            if (studentRepository.existsByAdmissionNoIgnoreCase(no)) {
                throw new DuplicateResourceException("Admission number " + no + " already exists.");
            }
            return no;
        }
        long next = (studentRepository.findMaxId() == null ? 0 : studentRepository.findMaxId()) + 1;
        String candidate = ReferenceGenerator.admissionNo(admissionDate.getYear(), next);
        while (studentRepository.existsByAdmissionNoIgnoreCase(candidate)) {
            candidate = ReferenceGenerator.admissionNo(admissionDate.getYear(), ++next);
        }
        return candidate;
    }

    private Integer resolveRollNumber(Long sectionId, Integer requested, Long studentId) {
        if (requested == null) {
            int roll = (int) studentRepository.countBySectionIdAndStatus(sectionId, StudentStatus.ACTIVE) + 1;
            while (studentId == null ? studentRepository.existsBySectionIdAndRollNumber(sectionId, roll)
                    : studentRepository.existsBySectionIdAndRollNumberAndIdNot(sectionId, roll, studentId)) {
                roll++;
            }
            return roll;
        }
        boolean taken = studentId == null ? studentRepository.existsBySectionIdAndRollNumber(sectionId, requested)
                : studentRepository.existsBySectionIdAndRollNumberAndIdNot(sectionId, requested, studentId);
        if (taken) {
            throw new DuplicateResourceException("Roll number " + requested + " is already assigned in this section.");
        }
        return requested;
    }

    /** Siblings share a parent record matched on the primary mobile number. */
    private Parent resolveParent(StudentForm form, Parent current) {
        Parent parent = current;
        if (parent == null || !form.getParentPhone().trim().equals(parent.getPrimaryPhone())) {
            parent = parentRepository.findFirstByPrimaryPhone(form.getParentPhone().trim()).orElse(null);
        }
        if (parent == null) {
            parent = new Parent();
        }
        mapper.updateParent(form, parent);
        return parentRepository.save(parent);
    }
}
