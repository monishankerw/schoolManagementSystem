package com.school.service;

import com.school.entity.Document;
import com.school.entity.DocumentContent;
import com.school.entity.Employee;
import com.school.entity.Homework;
import com.school.entity.Student;
import com.school.exception.BusinessException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.DocumentContentRepository;
import com.school.repository.DocumentRepository;
import com.school.repository.EmployeeRepository;
import com.school.repository.StudentRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import com.school.utility.ImageInspector;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Files of students and staff (certificates, identity papers) and attachments of homework. OWNER and PRINCIPAL add and
 * remove them; other people only see their own ones, parents those of their children.
 */
@Service
public class DocumentService {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    private final DocumentRepository documents;
    private final DocumentContentRepository contents;
    private final StudentRepository students;
    private final EmployeeRepository employees;
    private final PortalAccessService portalAccess;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public DocumentService(DocumentRepository documents, DocumentContentRepository contents, StudentRepository students,
                           EmployeeRepository employees, PortalAccessService portalAccess, CurrentUserService currentUserService,
                           AuditService auditService) {
        this.documents = documents;
        this.contents = contents;
        this.students = students;
        this.employees = employees;
        this.portalAccess = portalAccess;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    /** For the office only. */
    @Transactional(readOnly = true)
    public Page<Document> search(String q, Pageable pageable) {
        return documents.search(q, pageable);
    }

    /** The user's own files, or those of the user's children. */
    @Transactional(readOnly = true)
    public List<Document> own(SecurityUser user) {
        if (user.isPortalUser()) {
            List<Long> ids = portalAccess.accessibleStudents(user).stream().map(Student::getId).toList();
            return ids.isEmpty() ? List.of() : documents.findByStudents(ids);
        }
        return employees.findByUserId(user.getId()).map(e -> documents.findByEmployee(e.getId())).orElse(List.of());
    }

    @Transactional(readOnly = true)
    public List<Document> ofStudent(Long studentId) {
        return documents.findByStudents(List.of(studentId));
    }

    @Transactional(readOnly = true)
    public List<Document> ofEmployee(Long employeeId) {
        return documents.findByEmployee(employeeId);
    }

    /** Exactly one person. Both are looked up in the current school. */
    @Transactional
    public Document add(Long studentId, Long employeeId, String title, byte[] bytes, String fileName) {
        if ((studentId == null) == (employeeId == null)) {
            throw new BusinessException("Choose one student or one employee.");
        }
        if (!StringUtils.hasText(title) || title.trim().length() > 150) {
            throw new BusinessException("Give the document a title of at most 150 characters.");
        }
        Document d = new Document();
        if (studentId != null) {
            d.setStudent(students.findById(studentId).orElseThrow(() -> new ResourceNotFoundException("Student", studentId)));
        } else {
            d.setEmployee(employees.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId)));
        }
        d.setTitle(title.trim());
        Document saved = store(d, bytes, fileName);
        auditService.log("CREATE", "Document", saved.getId(), saved.getTitle());
        return saved;
    }

    /** Replaces the attachment of a homework. */
    @Transactional
    public void attach(Homework homework, byte[] bytes, String fileName) {
        detach(homework);
        Document d = new Document();
        d.setHomework(homework);
        d.setTitle("Attachment");
        store(d, bytes, fileName);
    }

    @Transactional
    public void detach(Homework homework) {
        List<Document> old = documents.findByHomework(List.of(homework.getId()));
        documents.deleteAll(old);
        documents.flush();
    }

    /** Homework id to its attachment. */
    @Transactional(readOnly = true)
    public Map<Long, Document> attachments(Collection<Homework> homework) {
        return homework.isEmpty() ? Map.of() : documents.findByHomework(homework.stream().map(Homework::getId).toList()).stream()
                .collect(Collectors.toMap(d -> d.getHomework().getId(), Function.identity()));
    }

    @Transactional
    public void delete(Long id) {
        Document d = documents.findById(id).filter(x -> x.getHomework() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Document", id));
        documents.delete(d);
        auditService.log("DELETE", "Document", id, d.getTitle());
    }

    /** The answer for somebody else's file is the same as for one that does not exist. */
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> download(SecurityUser user, Long id) {
        Document d = documents.findById(id).filter(x -> x.getHomework() == null && mayRead(user, x))
                .orElseThrow(() -> new ResourceNotFoundException("Document", id));
        return file(d);
    }

    private boolean mayRead(SecurityUser user, Document d) {
        if (TeachingScope.isOffice(user)) {
            return true;
        }
        if (d.getStudent() != null) {
            return portalAccess.accessibleStudents(user).stream().anyMatch(s -> Objects.equals(s.getId(), d.getStudent().getId()));
        }
        return !user.isPortalUser() && employees.findByUserId(user.getId())
                .filter(e -> Objects.equals(e.getId(), d.getEmployee().getId())).isPresent();
    }

    /** Always a download, never shown inside the site: an uploaded file must not run there. */
    ResponseEntity<byte[]> file(Document d) {
        byte[] bytes = contents.findByDocumentId(d.getId()).map(DocumentContent::getContent)
                .orElseThrow(() -> new ResourceNotFoundException("Document", d.getId()));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(d.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.getFileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff").header(HttpHeaders.CACHE_CONTROL, "private, no-store").body(bytes);
    }

    private Document store(Document d, byte[] bytes, String fileName) {
        String type = typeOf(bytes);
        d.setContentType(type);
        d.setFileName(safeName(fileName, type));
        d.setFileSize(bytes.length);
        d.setUploadedBy(currentUserService.currentUserReference());
        Document saved = documents.saveAndFlush(d);
        DocumentContent c = new DocumentContent();
        c.setDocumentId(saved.getId());
        c.setContent(bytes);
        contents.save(c);
        return saved;
    }

    /** By the content; the name and type sent by the browser prove nothing. */
    static String typeOf(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("Choose a file.");
        }
        if (bytes.length > MAX_BYTES) {
            throw new BusinessException("The file is larger than 5 MB.");
        }
        if (bytes.length > 5 && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
            return "application/pdf";
        }
        ImageInspector.ImageInfo image = ImageInspector.inspect(bytes);
        if (image == null || image.contentType() == null || image.contentType().equals("image/gif")) {
            throw new BusinessException("Only PDF, JPG, PNG and WebP files are accepted.");
        }
        return image.contentType();
    }

    static String safeName(String name, String type) {
        String base = name == null ? "" : name.replaceAll(".*[/\\\\]", "").replaceAll("\\.[^.]*$", "").replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        base = base.isEmpty() ? "document" : base.substring(0, Math.min(base.length(), 100));
        return base + switch (type) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }
}
