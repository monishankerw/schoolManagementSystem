package com.school.service;

import com.school.dto.LeaveForm;
import com.school.entity.Employee;
import com.school.entity.LeaveRequest;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.LeaveStatus;
import com.school.entity.enums.RoleName;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.EmployeeRepository;
import com.school.repository.LeaveRequestRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Leave of staff and students. OWNER and PRINCIPAL decide all requests, class teachers those of their students, nobody the
 * own one. Approved leave of a student is filled in on the attendance sheet.
 */
@Service
public class LeaveService {

    private final LeaveRequestRepository requests;
    private final EmployeeRepository employees;
    private final PortalAccessService portalAccess;
    private final TeachingScope scope;
    private final NotificationService notifications;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public LeaveService(LeaveRequestRepository requests, EmployeeRepository employees, PortalAccessService portalAccess,
                        TeachingScope scope, NotificationService notifications, CurrentUserService currentUserService,
                        AuditService auditService) {
        this.requests = requests;
        this.employees = employees;
        this.portalAccess = portalAccess;
        this.scope = scope;
        this.notifications = notifications;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    /** The user's own requests, or those of the user's children. */
    @Transactional(readOnly = true)
    public List<LeaveRequest> own(SecurityUser user) {
        if (user.isPortalUser()) {
            List<Long> ids = portalAccess.accessibleStudents(user).stream().map(Student::getId).toList();
            return ids.isEmpty() ? List.of() : requests.findByStudents(ids);
        }
        return employees.findByUserId(user.getId()).map(e -> requests.findByEmployee(e.getId())).orElse(List.of());
    }

    /** False for office accounts that belong to no employee record. */
    @Transactional(readOnly = true)
    public boolean mayAsk(SecurityUser user) {
        return user.isPortalUser() ? !portalAccess.accessibleStudents(user).isEmpty() : employees.findByUserId(user.getId()).isPresent();
    }

    @Transactional
    public LeaveRequest ask(SecurityUser user, LeaveForm form) {
        LeaveRequest r = new LeaveRequest();
        if (user.isPortalUser()) {
            r.setStudent(portalAccess.requireAccessibleStudent(user, form.getStudentId()));
        } else {
            r.setEmployee(employees.findByUserId(user.getId())
                    .orElseThrow(() -> new BusinessException("This login is not linked to an employee record.")));
        }
        if (form.getFromDate().isBefore(LocalDate.now().minusDays(30))) {
            throw new BusinessException("The first day can be at most 30 days ago.");
        }
        if (requests.overlaps(r.getEmployee() == null ? null : r.getEmployee().getId(), r.getStudent() == null ? null : r.getStudent().getId(),
                form.getFromDate(), form.getToDate())) {
            throw new BusinessException("There is already a request for some of these days.");
        }
        r.setLeaveType(form.getLeaveType());
        r.setFromDate(form.getFromDate());
        r.setToDate(form.getToDate());
        r.setReason(form.getReason().trim());
        r.setRequestedBy(currentUserService.currentUserReference());
        LeaveRequest saved = requests.save(r);
        auditService.log("CREATE", "LeaveRequest", saved.getId(), period(saved));
        String title = "Leave request";
        String text = saved.getPersonName() + ", " + period(saved);
        User classTeacher = classTeacher(saved.getStudent());
        if (classTeacher != null) {
            notifications.notify(classTeacher, title, text, "/leave/requests");
        } else {
            notifications.notifyRoles(title, text, "/leave/requests", RoleName.PRINCIPAL, RoleName.OWNER);
        }
        return saved;
    }

    private static User classTeacher(Student s) {
        return s == null || s.getSection() == null || s.getSection().getClassTeacher() == null ? null
                : s.getSection().getClassTeacher().getEmployee().getUser();
    }

    private static String period(LeaveRequest r) {
        return r.getFromDate() + (r.getDays() == 1 ? "" : " to " + r.getToDate());
    }

    @Transactional
    public void cancel(SecurityUser user, Long id) {
        LeaveRequest r = get(id);
        if (own(user).stream().noneMatch(x -> x.getId().equals(id))) {
            throw new ResourceNotFoundException("Leave request", id);
        }
        requirePending(r);
        r.setStatus(LeaveStatus.CANCELLED);
        auditService.log("CANCEL", "LeaveRequest", id, period(r));
    }

    /** What this member of staff may decide on. */
    @Transactional(readOnly = true)
    public Page<LeaveRequest> toDecide(SecurityUser user, LeaveStatus status, Pageable pageable) {
        if (TeachingScope.isOffice(user)) {
            return requests.findAllWith(status, pageable);
        }
        List<Long> sections = scope.classTeacherOf(user);
        return sections.isEmpty() ? Page.empty(pageable) : requests.findOfSections(sections, status, pageable);
    }

    @Transactional
    public LeaveRequest decide(SecurityUser user, Long id, boolean approve, String note) {
        LeaveRequest r = get(id);
        Employee own = employees.findByUserId(user.getId()).orElse(null);
        if (own != null && r.getEmployee() != null && Objects.equals(own.getId(), r.getEmployee().getId())) {
            throw new BusinessException("Somebody else has to decide on your own leave.");
        }
        if (!TeachingScope.isOffice(user)
                && (r.getStudent() == null || !scope.classTeacherOf(user).contains(r.getStudent().getSection().getId()))) {
            throw new ResourceNotFoundException("Leave request", id);
        }
        requirePending(r);
        String text = note == null || note.isBlank() ? null : note.trim();
        if (text != null && text.length() > 300) {
            throw new BusinessException("The note can have at most 300 characters.");
        }
        r.setStatus(approve ? LeaveStatus.APPROVED : LeaveStatus.REJECTED);
        r.setDecidedBy(currentUserService.currentUserReference());
        r.setDecidedAt(LocalDateTime.now());
        r.setDecisionNote(text);
        auditService.log(approve ? "APPROVE" : "REJECT", "LeaveRequest", id, r.getPersonName() + ", " + period(r));
        String title = approve ? "Leave approved" : "Leave not approved";
        String message = r.getPersonName() + ", " + period(r) + (text == null ? "" : ": " + text);
        if (r.getEmployee() != null) {
            tell(r.getEmployee().getUser(), title, message);
        } else {
            tell(r.getStudent().getUser(), title, message);
            tell(r.getStudent().getParent() == null ? null : r.getStudent().getParent().getUser(), title, message);
        }
        return r;
    }

    private void tell(User user, String title, String message) {
        if (user != null) {
            notifications.notify(user, title, message, "/leave");
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> studentsOnLeave(Collection<Long> studentIds, LocalDate day) {
        return studentIds.isEmpty() ? Set.of() : new HashSet<>(requests.studentsOnLeave(studentIds, day));
    }

    private LeaveRequest get(Long id) {
        return requests.findDetails(id).orElseThrow(() -> new ResourceNotFoundException("Leave request", id));
    }

    private static void requirePending(LeaveRequest r) {
        if (r.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessException("This request has been decided already.");
        }
    }
}
