package com.school.service;

import com.school.dto.HomeworkForm;
import com.school.entity.Document;
import com.school.entity.Homework;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.Subject;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.HomeworkRepository;
import com.school.repository.StudentRepository;
import com.school.repository.SubjectRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Homework per section. Teachers work with the sections they teach; the office with all of them. */
@Service
public class HomeworkService {

    /** The portal shows homework until this many days after it was due. */
    private static final int KEEP_DAYS = 30;

    private final HomeworkRepository homework;
    private final SubjectRepository subjects;
    private final StudentRepository students;
    private final TeachingScope scope;
    private final DocumentService documents;
    private final PortalAccessService portalAccess;
    private final NotificationService notifications;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final com.school.repository.BulkSaveRepository bulkSave;

    public HomeworkService(HomeworkRepository homework, SubjectRepository subjects, StudentRepository students, TeachingScope scope,
                           DocumentService documents, PortalAccessService portalAccess, NotificationService notifications,
                           CurrentUserService currentUserService, AuditService auditService,
                           com.school.repository.BulkSaveRepository bulkSave) {
        this.bulkSave = bulkSave;
        this.homework = homework;
        this.subjects = subjects;
        this.students = students;
        this.scope = scope;
        this.documents = documents;
        this.portalAccess = portalAccess;
        this.notifications = notifications;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    /** @param sectionId null for all sections of this member of staff */
    @Transactional(readOnly = true)
    public Page<Homework> search(SecurityUser user, Long sectionId, String q, Pageable pageable) {
        List<Long> own = scope.sectionsOf(user).stream().map(Section::getId)
                .filter(id -> sectionId == null || id.equals(sectionId)).toList();
        return own.isEmpty() ? Page.empty(pageable) : homework.search(own, q, pageable);
    }

    @Transactional(readOnly = true)
    public List<Homework> ofStudent(Student student) {
        return student.getSection() == null ? List.of()
                : homework.findForSection(student.getSection().getId(), LocalDate.now().minusDays(KEEP_DAYS));
    }

    @Transactional(readOnly = true)
    public HomeworkForm formFor(SecurityUser user, Long id) {
        Homework h = requireEditable(user, id);
        HomeworkForm f = new HomeworkForm();
        f.setId(h.getId());
        f.setSectionId(h.getSection().getId());
        f.setSubjectId(h.getSubject().getId());
        f.setTitle(h.getTitle());
        f.setDescription(h.getDescription());
        f.setDueDate(h.getDueDate());
        return f;
    }

    /** @param file null keeps the attachment there is */
    @Transactional
    public Homework save(SecurityUser user, HomeworkForm form, byte[] file, String fileName) {
        boolean creating = form.getId() == null;
        Homework h = creating ? new Homework() : requireEditable(user, form.getId());
        Section section = scope.sectionsOf(user).stream().filter(s -> s.getId().equals(form.getSectionId())).findFirst()
                .orElseThrow(() -> new BusinessException("Choose a section you teach."));
        Subject subject = subjects.findById(form.getSubjectId())
                .filter(s -> s.getSchoolClass().getId().equals(section.getSchoolClass().getId()))
                .orElseThrow(() -> new BusinessException("This subject is not taught in the chosen section."));
        if (creating && form.getDueDate().isBefore(LocalDate.now())) {
            throw new BusinessException("The due date cannot be in the past.");
        }
        h.setSection(section);
        h.setSubject(subject);
        h.setTitle(form.getTitle().trim());
        h.setDescription(form.getDescription().trim());
        h.setDueDate(form.getDueDate());
        if (creating) {
            h.setAssignedBy(currentUserService.currentUserReference());
        }
        Homework saved = homework.saveAndFlush(h);
        if (file != null && file.length > 0) {
            documents.attach(saved, file, fileName);
        }
        auditService.log(creating ? "CREATE" : "UPDATE", "Homework", saved.getId(), saved.getTitle());
        if (creating) {
            tellFamilies(saved);
        }
        return saved;
    }

    private void tellFamilies(Homework h) {
        String title = "Homework: " + (h.getSubject().getName().length() > 100 ? h.getSubject().getName().substring(0, 100) : h.getSubject().getName());
        String text = h.getTitle() + ", due " + h.getDueDate();
        List<com.school.entity.Notification> list = new java.util.ArrayList<>();
        for (Student s : students.findActiveBySection(h.getSection().getId())) {
            String link = "/portal/homework?studentId=" + s.getId();
            if (s.getUser() != null) {
                list.add(notifications.create(s.getUser(), title, text, link));
            }
            if (s.getParent() != null && s.getParent().getUser() != null) {
                list.add(notifications.create(s.getParent().getUser(), title, s.getFirstName() + ": " + text, link));
            }
        }
        bulkSave.saveNotifications(list);
    }

    @Transactional
    public void delete(SecurityUser user, Long id) {
        Homework h = requireEditable(user, id);
        documents.detach(h);
        homework.delete(h);
        auditService.log("DELETE", "Homework", id, h.getTitle());
    }

    /** Teachers change what they gave themselves; the office may change everything. */
    public boolean mayEdit(SecurityUser user, Homework h) {
        return TeachingScope.isOffice(user) || user != null && user.hasRole("TEACHER") && h.getAssignedBy() != null
                && Objects.equals(h.getAssignedBy().getId(), user.getId());
    }

    private Homework requireEditable(SecurityUser user, Long id) {
        Homework h = homework.findDetails(id).orElseThrow(() -> new ResourceNotFoundException("Homework", id));
        if (!mayEdit(user, h)) {
            throw new AccessDeniedException("This homework was given by somebody else.");
        }
        return h;
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> attachment(SecurityUser user, Long id) {
        Homework h = homework.findDetails(id).orElseThrow(() -> new ResourceNotFoundException("Homework", id));
        Long section = h.getSection().getId();
        boolean allowed = user.isPortalUser()
                ? portalAccess.accessibleStudents(user).stream().anyMatch(s -> s.getSection() != null && s.getSection().getId().equals(section))
                : scope.sectionsOf(user).stream().anyMatch(s -> s.getId().equals(section));
        Document d = documents.attachments(List.of(h)).get(id);
        if (!allowed || d == null) {
            throw new ResourceNotFoundException("Homework file", id);
        }
        return documents.file(d);
    }
}
