package com.school.service;

import com.school.entity.FeePayment;
import com.school.entity.Student;
import com.school.repository.FeePaymentRepository;
import com.school.repository.ParentRepository;
import com.school.repository.StudentRepository;
import com.school.security.SecurityUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Resolves which students a portal user may see. A student sees only themself; a parent sees only their own
 * children. Every portal request goes through {@link #requireAccessibleStudent} so ids in URLs cannot be tampered
 * with to read another family's data (broken access control).
 */
@Service
public class PortalAccessService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final FeePaymentRepository feePaymentRepository;

    public PortalAccessService(StudentRepository studentRepository, ParentRepository parentRepository,
                               FeePaymentRepository feePaymentRepository) {
        this.studentRepository = studentRepository;
        this.parentRepository = parentRepository;
        this.feePaymentRepository = feePaymentRepository;
    }

    @Transactional(readOnly = true)
    public List<Student> accessibleStudents(SecurityUser user) {
        if (user == null) {
            return List.of();
        }
        if (user.hasRole("STUDENT")) {
            return studentRepository.findByUserId(user.getId()).map(List::of).orElse(List.of());
        }
        if (user.hasRole("PARENT")) {
            return parentRepository.findByUserId(user.getId())
                    .map(p -> studentRepository.findByParentId(p.getId()))
                    .orElse(List.of());
        }
        return List.of();
    }

    /** The requested student if the user may see them, the first accessible student when id is null. */
    @Transactional(readOnly = true)
    public Student requireAccessibleStudent(SecurityUser user, Long studentId) {
        return requireOneOf(accessibleStudents(user), studentId);
    }

    /** Same check against the user's students when they have been loaded already. */
    public Student requireOneOf(List<Student> students, Long studentId) {
        if (students.isEmpty()) {
            throw new AccessDeniedException("No student is linked to this account.");
        }
        if (studentId == null) {
            return students.get(0);
        }
        return students.stream().filter(s -> Objects.equals(s.getId(), studentId)).findFirst()
                .orElseThrow(() -> new AccessDeniedException("You cannot view this student's records."));
    }

    /** The payment if it belongs to one of the user's students. */
    @Transactional(readOnly = true)
    public FeePayment requireAccessiblePayment(SecurityUser user, Long paymentId) {
        FeePayment payment = feePaymentRepository.findWithDetailsById(paymentId)
                .orElseThrow(() -> new AccessDeniedException("Payment not found."));
        requireAccessibleStudent(user, payment.getStudent().getId());
        return payment;
    }
}
