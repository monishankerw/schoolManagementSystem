package com.school.controller;

import com.school.dto.HomeworkForm;
import com.school.entity.Homework;
import com.school.entity.Section;
import com.school.entity.Subject;
import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.AcademicService;
import com.school.service.DocumentService;
import com.school.service.HomeworkService;
import com.school.service.TeachingScope;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Homework given by teachers. Families read it in the portal; both download attachments here. */
@Controller
@RequestMapping("/homework")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class HomeworkController {

    private final HomeworkService homework;
    private final TeachingScope scope;
    private final AcademicService academics;
    private final DocumentService documents;

    public HomeworkController(HomeworkService homework, TeachingScope scope, AcademicService academics, DocumentService documents) {
        this.homework = homework;
        this.scope = scope;
        this.academics = academics;
        this.documents = documents;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String list(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long sectionId,
                       @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String sort, Model model) {
        Page<Homework> found = homework.search(user, sectionId, PageUtils.normalize(q), PageUtils.pageable(page, size, sort,
                Set.of("title", "dueDate"), Sort.by(Sort.Direction.DESC, "dueDate", "id")));
        model.addAttribute("homework", found);
        model.addAttribute("files", documents.attachments(found.getContent()));
        model.addAttribute("editable", found.getContent().stream().filter(h -> homework.mayEdit(user, h)).map(Homework::getId).collect(Collectors.toSet()));
        model.addAttribute("sections", scope.sectionsOf(user));
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        Map<String, Object> filters = new java.util.LinkedHashMap<>();
        filters.put("sectionId", sectionId);
        filters.put("q", q);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        return "homework/list";
    }

    @GetMapping("/new")
    public String create(@AuthenticationPrincipal SecurityUser user, Model model) {
        model.addAttribute("homeworkForm", new HomeworkForm());
        return form(user, model);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user, Model model) {
        model.addAttribute("homeworkForm", homework.formFor(user, id));
        return form(user, model);
    }

    @PostMapping({"", "/{id}"})
    public String save(@PathVariable(required = false) Long id, @AuthenticationPrincipal SecurityUser user,
                       @Valid @ModelAttribute("homeworkForm") HomeworkForm form, BindingResult result,
                       @RequestParam(name = "file", required = false) MultipartFile file, Model model, RedirectAttributes redirect) throws IOException {
        form.setId(id);
        if (!result.hasErrors()) {
            try {
                homework.save(user, form, file == null || file.isEmpty() ? null : file.getBytes(), file == null ? null : file.getOriginalFilename());
                redirect.addFlashAttribute("successMessage", "Homework saved.");
                return "redirect:/homework";
            } catch (BusinessException e) {
                result.reject("homework", e.getMessage());
            }
        }
        return form(user, model);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user, RedirectAttributes redirect) {
        homework.delete(user, id);
        redirect.addFlashAttribute("successMessage", "Homework deleted.");
        return "redirect:/homework";
    }

    @GetMapping("/{id}/file")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER','STUDENT','PARENT')")
    public ResponseEntity<byte[]> file(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user) {
        return homework.attachment(user, id);
    }

    /** Only subjects of classes the teacher has; the page narrows them to the chosen section. */
    private String form(SecurityUser user, Model model) {
        List<Section> sections = scope.sectionsOf(user);
        Set<Long> classes = sections.stream().map(s -> s.getSchoolClass().getId()).collect(Collectors.toSet());
        List<Subject> subjects = academics.allSubjects().stream().filter(s -> classes.contains(s.getSchoolClass().getId())).toList();
        model.addAttribute("sections", sections);
        model.addAttribute("subjects", subjects);
        return "homework/form";
    }
}
