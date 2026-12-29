package com.school.api;

import com.school.dto.ApiModels.PageView;
import com.school.dto.HomeworkForm;
import com.school.dto.LeaveForm;
import com.school.entity.Document;
import com.school.entity.Homework;
import com.school.entity.LeaveRequest;
import com.school.entity.enums.LeaveStatus;
import com.school.entity.enums.LeaveType;
import com.school.security.SecurityUser;
import com.school.service.DocumentService;
import com.school.service.HomeworkService;
import com.school.service.LeaveService;
import com.school.service.PortalAccessService;
import com.school.service.TeachingScope;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Homework, leave and documents. The services decide who may see and change what, as for the pages. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT','LIBRARIAN','EMPLOYEE','STUDENT','PARENT')")
public class SchoolLifeApiController {

    private static final String STAFF = "hasAnyRole('OWNER','PRINCIPAL','TEACHER')";
    private static final String OFFICE = "hasAnyRole('OWNER','PRINCIPAL')";

    private final HomeworkService homework;
    private final LeaveService leave;
    private final DocumentService documents;
    private final PortalAccessService portalAccess;

    public SchoolLifeApiController(HomeworkService homework, LeaveService leave, DocumentService documents, PortalAccessService portalAccess) {
        this.homework = homework;
        this.leave = leave;
        this.documents = documents;
        this.portalAccess = portalAccess;
    }

    // ---------- homework ----------

    public record HomeworkView(Long id, Long sectionId, String section, Long subjectId, String subject, String title,
                               String description, LocalDate dueDate, String assignedBy, boolean hasFile) {
    }

    private List<HomeworkView> views(List<Homework> list) {
        var files = documents.attachments(list);
        return list.stream().map(h -> new HomeworkView(h.getId(), h.getSection().getId(), h.getSection().getDisplayName(),
                h.getSubject().getId(), h.getSubject().getName(), h.getTitle(), h.getDescription(), h.getDueDate(),
                h.getAssignedBy() == null ? null : h.getAssignedBy().getFullName(), files.containsKey(h.getId()))).toList();
    }

    @GetMapping("/homework")
    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public PageView<HomeworkView> homework(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long sectionId,
                                           @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        var p = homework.search(user, sectionId, PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "dueDate", "id")));
        return new PageView<>(views(p.getContent()), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }

    @GetMapping("/portal/children/{studentId}/homework")
    @PreAuthorize("hasAnyRole('STUDENT','PARENT')")
    @Transactional(readOnly = true)
    public List<HomeworkView> homeworkOfChild(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return views(homework.ofStudent(portalAccess.requireAccessibleStudent(user, studentId)));
    }

    @PostMapping("/homework")
    @PreAuthorize(STAFF)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public HomeworkView create(@AuthenticationPrincipal SecurityUser user, @Valid @RequestBody HomeworkForm form) {
        form.setId(null);
        return views(List.of(homework.save(user, form, null, null))).get(0);
    }

    @PutMapping("/homework/{id}")
    @PreAuthorize(STAFF)
    @Transactional
    public HomeworkView update(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id, @Valid @RequestBody HomeworkForm form) {
        form.setId(id);
        return views(List.of(homework.save(user, form, null, null))).get(0);
    }

    @DeleteMapping("/homework/{id}")
    @PreAuthorize(STAFF)
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        homework.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/homework/{id}/file")
    public ResponseEntity<byte[]> file(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        return homework.attachment(user, id);
    }

    // ---------- leave ----------

    public record LeaveView(Long id, String person, String personType, LeaveType type, LocalDate fromDate, LocalDate toDate, long days,
                            String reason, LeaveStatus status, String decidedBy, String note) {
        static LeaveView of(LeaveRequest r) {
            return new LeaveView(r.getId(), r.getPersonName(), r.getEmployee() != null ? "EMPLOYEE" : "STUDENT", r.getLeaveType(),
                    r.getFromDate(), r.getToDate(), r.getDays(), r.getReason(), r.getStatus(),
                    r.getDecidedBy() == null ? null : r.getDecidedBy().getFullName(), r.getDecisionNote());
        }
    }

    public record Decision(@jakarta.validation.constraints.NotNull Boolean approve, String note) {
    }

    @GetMapping("/leave")
    @Transactional(readOnly = true)
    public List<LeaveView> ownLeave(@AuthenticationPrincipal SecurityUser user) {
        return leave.own(user).stream().map(LeaveView::of).toList();
    }

    @PostMapping("/leave")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public LeaveView ask(@AuthenticationPrincipal SecurityUser user, @Valid @RequestBody LeaveForm form) {
        return LeaveView.of(leave.ask(user, form));
    }

    @PostMapping("/leave/{id}/cancel")
    public ResponseEntity<Void> cancel(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        leave.cancel(user, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/leave/requests")
    @PreAuthorize(STAFF)
    @Transactional(readOnly = true)
    public PageView<LeaveView> requests(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) LeaveStatus status,
                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(leave.toDecide(user, status, PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "fromDate", "id"))), LeaveView::of);
    }

    @PostMapping("/leave/{id}/decide")
    @PreAuthorize(STAFF)
    @Transactional
    public LeaveView decide(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id, @Valid @RequestBody Decision body) {
        return LeaveView.of(leave.decide(user, id, body.approve(), body.note()));
    }

    // ---------- documents ----------

    public record DocumentView(Long id, String title, String fileName, String contentType, long size, Long studentId, Long employeeId) {
        static DocumentView of(Document d) {
            return new DocumentView(d.getId(), d.getTitle(), d.getFileName(), d.getContentType(), d.getFileSize(),
                    d.getStudent() == null ? null : d.getStudent().getId(), d.getEmployee() == null ? null : d.getEmployee().getId());
        }
    }

    /** The office gets everybody's, other people their own. */
    @GetMapping("/documents")
    @Transactional(readOnly = true)
    public PageView<DocumentView> documents(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) String q,
                                            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        if (TeachingScope.isOffice(user)) {
            return PageView.of(documents.search(PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(),
                    Sort.by(Sort.Direction.DESC, "id"))), DocumentView::of);
        }
        List<DocumentView> own = documents.own(user).stream().map(DocumentView::of).toList();
        return new PageView<>(own, 0, own.size(), own.size(), 1);
    }

    @PostMapping("/documents")
    @PreAuthorize(OFFICE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public DocumentView add(@RequestParam(required = false) Long studentId, @RequestParam(required = false) Long employeeId,
                            @RequestParam String title, @RequestPart("file") MultipartFile file) throws IOException {
        return DocumentView.of(documents.add(studentId, employeeId, title, file.getBytes(), file.getOriginalFilename()));
    }

    @GetMapping("/documents/{id}/file")
    public ResponseEntity<byte[]> document(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        return documents.download(user, id);
    }

    @DeleteMapping("/documents/{id}")
    @PreAuthorize(OFFICE)
    public ResponseEntity<Void> deleteDocument(@PathVariable Long id) {
        documents.delete(id);
        return ResponseEntity.noContent().build();
    }
}
