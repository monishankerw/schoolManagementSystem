package com.school.controller;

import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.DocumentService;
import com.school.service.TeachingScope;
import com.school.utility.PageUtils;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/** Files of students and staff. The office adds them on the page of the person. */
@Controller
@RequestMapping("/documents")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','ACCOUNTANT','LIBRARIAN','EMPLOYEE','STUDENT','PARENT')")
public class DocumentController {

    private final DocumentService documents;

    public DocumentController(DocumentService documents) {
        this.documents = documents;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String list(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size, Model model) {
        boolean office = TeachingScope.isOffice(user);
        if (office) {
            var found = documents.search(PageUtils.normalize(q), PageUtils.pageable(page, size, null, Set.of(), Sort.by(Sort.Direction.DESC, "id")));
            model.addAttribute("found", found);
            model.addAttribute("documents", found.getContent());
        } else {
            model.addAttribute("documents", documents.own(user));
        }
        model.addAttribute("office", office);
        model.addAttribute("q", q);
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("q", q == null ? "" : q)));
        return "document/list";
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user) {
        return documents.download(user, id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String add(@RequestParam(required = false) Long studentId, @RequestParam(required = false) Long employeeId,
                      @RequestParam String title, @RequestParam MultipartFile file, RedirectAttributes redirect) throws IOException {
        try {
            documents.add(studentId, employeeId, title, file.getBytes(), file.getOriginalFilename());
            redirect.addFlashAttribute("successMessage", "Document saved.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:" + (studentId != null ? "/students/" + studentId : employeeId != null ? "/employees/" + employeeId : "/documents");
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        documents.delete(id);
        redirect.addFlashAttribute("successMessage", "Document deleted.");
        return "redirect:/documents";
    }
}
