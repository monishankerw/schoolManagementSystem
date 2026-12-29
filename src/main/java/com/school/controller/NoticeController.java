package com.school.controller;

import com.school.dto.NoticeForm;
import com.school.entity.Notice;
import com.school.entity.enums.NoticeAudience;
import com.school.security.SecurityUser;
import com.school.service.NoticeService;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Notice board. Everyone reads notices meant for their audience; OWNER and PRINCIPAL manage them. */
@Controller
@RequestMapping("/notices")
public class NoticeController {

    private static final String WRITE = "hasAnyRole('OWNER','PRINCIPAL')";
    private static final Set<String> SORTABLE = Set.of("title", "publishDate", "expiryDate", "audience");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "pinned")
            .and(Sort.by(Sort.Direction.DESC, "publishDate")).and(Sort.by(Sort.Direction.DESC, "id"));

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(required = false) String sort,
                       @AuthenticationPrincipal SecurityUser user,
                       Authentication authentication,
                       Model model) {
        boolean manager = canManage(user, authentication);
        Pageable pageable = PageUtils.pageable(page, size, sort, SORTABLE, DEFAULT_SORT);
        Page<Notice> notices = manager
                ? noticeService.search(PageUtils.normalize(q), pageable)
                : noticeService.searchActive(PageUtils.normalize(q), audiences(user, authentication), pageable);
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("notices", notices);
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        model.addAttribute("canManage", manager);
        return "notice/list";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user,
                       Authentication authentication, Model model) {
        Notice notice = noticeService.getForView(id);
        boolean manager = canManage(user, authentication);
        if (!manager) {
            boolean allowed = user != null ? noticeService.canView(user, notice)
                    : audiences(null, authentication).contains(notice.getAudience());
            if (!allowed || !noticeService.isActive(notice)) {
                throw new AccessDeniedException("Notice " + id + " is not addressed to this user");
            }
        }
        model.addAttribute("notice", notice);
        model.addAttribute("canManage", manager);
        model.addAttribute("active", noticeService.isActive(notice));
        return "notice/view";
    }

    @GetMapping("/new")
    @PreAuthorize(WRITE)
    public String newForm(Model model) {
        model.addAttribute("noticeForm", new NoticeForm());
        return formView(model);
    }

    @PostMapping
    @PreAuthorize(WRITE)
    public String create(@Valid @ModelAttribute("noticeForm") NoticeForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        form.setId(null);
        if (result.hasErrors()) {
            return formView(model);
        }
        Notice saved = noticeService.save(form);
        redirect.addFlashAttribute("successMessage", "Notice published.");
        return "redirect:/notices/" + saved.getId();
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(WRITE)
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("noticeForm", noticeService.formFor(id));
        return formView(model);
    }

    @PostMapping("/{id}")
    @PreAuthorize(WRITE)
    public String update(@PathVariable Long id, @Valid @ModelAttribute("noticeForm") NoticeForm form,
                         BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return formView(model);
        }
        noticeService.save(form);
        redirect.addFlashAttribute("successMessage", "Notice updated.");
        return "redirect:/notices/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize(WRITE)
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        noticeService.delete(id);
        redirect.addFlashAttribute("successMessage", "Notice deleted.");
        return "redirect:/notices";
    }

    private String formView(Model model) {
        model.addAttribute("audiences", NoticeAudience.values());
        return "notice/form";
    }

    /** Uses the SecurityUser when available, otherwise the granted authorities (e.g. mock users in tests). */
    private Set<NoticeAudience> audiences(SecurityUser user, Authentication authentication) {
        if (user != null) {
            return noticeService.audiencesFor(user);
        }
        return noticeService.audiencesForAuthorities(authentication == null ? null : authentication.getAuthorities());
    }

    private static boolean canManage(SecurityUser user, Authentication authentication) {
        if (user != null) {
            return user.hasRole("OWNER") || user.hasRole("PRINCIPAL");
        }
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_OWNER".equals(a.getAuthority()) || "ROLE_PRINCIPAL".equals(a.getAuthority()));
    }
}
