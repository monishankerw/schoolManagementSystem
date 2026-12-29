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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Self-registration of parent and student portal accounts.
 *
 * <p>An account can only be created for an existing, active admission and only after proving knowledge of details
 * the school holds: the parent's registered mobile number, or the student's date of birth. The same generic message
 * is returned for an unknown admission number and for wrong verification details, so the form cannot be used to
 * discover which admission numbers exist. Only PARENT and STUDENT roles can be obtained this way.</p>
 */
@Service
public class RegistrationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RegistrationService.class);

    static final String MISMATCH = "The details you entered do not match our records. "
            + "Check the admission number and verification details, or contact the office.";

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final UserService userService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AppProperties properties;

    public RegistrationService(StudentRepository studentRepository, ParentRepository parentRepository,
                               UserService userService, NotificationService notificationService,
                               AuditService auditService, AppProperties properties) {
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.userService = userService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.properties = properties;
    }

    public boolean isEnabled() {
        return properties.getRegistration().isEnabled();
    }

    @Transactional
    public User register(RegistrationForm form) {
        if (!isEnabled()) {
            throw new BusinessException("Online registration is disabled. Please contact the office.");
        }
        if (!form.isPasswordConfirmed()) {
            throw new BusinessException("Passwords do not match.");
        }
        String admissionNo = form.getAdmissionNo().trim();
        Student student = studentRepository.findByAdmissionNoForUpdate(admissionNo).orElse(null);
        if (student == null) {
            throw reject(form, "admission number not found");
        }
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw reject(form, "student status is " + student.getStatus());
        }

        User user = form.getAccountType() == RegistrationType.PARENT
                ? registerParent(form, student)
                : registerStudent(form, student);

        auditService.log("REGISTER", "User", user.getId(), "Self-registered " + form.getAccountType()
                + " account '" + user.getUsername() + "' for admission " + student.getAdmissionNo());
        notificationService.notifyRoles("New portal registration",
                user.getFullName() + " registered a " + form.getAccountType().name().toLowerCase()
                        + " account for " + student.getFullName() + " (" + student.getAdmissionNo() + ").",
                "/students/" + student.getId(), RoleName.OWNER);
        return user;
    }

    /**
     * The visitor always gets the same generic message (so the form cannot be used to probe admission numbers), but
     * the real reason goes to the server log and the audit trail (Admin > Audit logs) for the office.
     */
    private BusinessException reject(RegistrationForm form, String reason) {
        String detail = form.getAccountType() + " registration rejected for admission '" + form.getAdmissionNo().trim()
                + "' (username '" + form.getUsername() + "'): " + reason;
        log.info(detail);
        auditService.log("REGISTER_REJECTED", "Student", null, detail);
        return new BusinessException(MISMATCH);
    }

    private User registerParent(RegistrationForm form, Student student) {
        Parent parent = student.getParent();
        String phone = form.getParentPhone() == null ? null : form.getParentPhone().trim();
        if (parent == null) {
            throw reject(form, "student has no parent record");
        }
        if (phone == null || !(phone.equals(parent.getPrimaryPhone()) || phone.equals(parent.getSecondaryPhone()))) {
            throw reject(form, "mobile number does not match the parent's registered numbers");
        }
        if (parent.getUser() != null) {
            throw new DuplicateResourceException("A parent account already exists for this family. "
                    + "Sign in with it, or contact the office to reset it.");
        }
        User user = userService.createSelfRegisteredAccount(form.getUsername(), parent.getDisplayName(),
                form.getEmail(), RoleName.PARENT, form.getPassword());
        parent.setUser(user);
        parentRepository.save(parent);
        return user;
    }

    private User registerStudent(RegistrationForm form, Student student) {
        if (!Objects.equals(student.getDateOfBirth(), form.getDateOfBirth())) {
            throw reject(form, "date of birth does not match");
        }
        if (student.getUser() != null) {
            throw new DuplicateResourceException("A student account already exists for this admission number. "
                    + "Sign in with it, or contact the office to reset it.");
        }
        User user = userService.createSelfRegisteredAccount(form.getUsername(), student.getFullName(),
                form.getEmail(), RoleName.STUDENT, form.getPassword());
        student.setUser(user);
        studentRepository.save(student);
        return user;
    }
}
