package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.security.SecurityUser;
import com.school.service.*;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/** Notice board. Everyone reads the notices meant for them; OWNER and PRINCIPAL see and manage all. */
@RestController
@RequestMapping("/api/notices")
@PreAuthorize("isAuthenticated()")
public class NoticeApiController {

    private final NoticeService notices;

    public NoticeApiController(NoticeService notices) {
        this.notices = notices;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageView<NoticeView> list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal SecurityUser user) {
        var pageable = PageUtils.pageable(page, size, null, Set.of(), Sort.by(Sort.Direction.DESC, "pinned", "publishDate", "id"));
        return PageView.of(manages(user) ? notices.search(PageUtils.normalize(q), pageable)
                : notices.searchActive(PageUtils.normalize(q), notices.audiencesFor(user), pageable), NoticeView::of);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public NoticeView get(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user) {
        Notice notice = notices.getForView(id);
        if (!manages(user) && (!notices.canView(user, notice) || !notices.isActive(notice))) {
            throw new AccessDeniedException("Notice " + id + " is not addressed to this user");
        }
        return NoticeView.of(notice);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public NoticeView create(@Valid @RequestBody NoticeForm form) {
        form.setId(null);
        return NoticeView.of(notices.save(form));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public NoticeView update(@PathVariable Long id, @Valid @RequestBody NoticeForm form) {
        form.setId(id);
        return NoticeView.of(notices.save(form));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        notices.delete(id);
    }

    private static boolean manages(SecurityUser user) {
        return user.hasRole("OWNER") || user.hasRole("PRINCIPAL");
    }
}
