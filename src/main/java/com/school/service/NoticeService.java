package com.school.service;

import com.school.repository.UserRepository;
import com.school.email.EmailEvents;
import com.school.dto.NoticeForm;
import com.school.entity.Notice;
import com.school.entity.enums.NoticeAudience;
import com.school.entity.enums.RoleName;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.NoticeRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Notice board: announcements targeted at an audience, optionally pushed as notifications. */
@Service
public class NoticeService {

    private final NoticeRepository repository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final EmailEvents emailEvents;
    private final com.school.repository.UserRepository userRepository;

    public NoticeService(NoticeRepository repository, CurrentUserService currentUserService,
                         NotificationService notificationService, AuditService auditService, EmailEvents emailEvents, com.school.repository.UserRepository userRepository) {
        this.userRepository = userRepository;
        this.emailEvents = emailEvents;
        this.repository = repository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<Notice> search(String q, Pageable pageable) {
        return repository.search(q, pageable);
    }

    @Transactional(readOnly = true)
    public Notice get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Notice", id));
    }

    /** Active notices the given user is allowed to see. */
    @Transactional(readOnly = true)
    public List<Notice> latestFor(SecurityUser user, int limit) {
        return repository.findActiveForAudiences(audiencesFor(user), LocalDate.now(), PageRequest.of(0, limit));
    }

    /** True when the user may read the notice (used to protect the detail page). */
    public boolean canView(SecurityUser user, Notice notice) {
        return audiencesFor(user).contains(notice.getAudience());
    }

    public Set<NoticeAudience> audiencesFor(SecurityUser user) {
        if (user == null) {
            return EnumSet.of(NoticeAudience.ALL);
        }
        if (user.hasRole("OWNER") || user.hasRole("PRINCIPAL")) {
            return EnumSet.allOf(NoticeAudience.class);
        }
        EnumSet<NoticeAudience> set = EnumSet.of(NoticeAudience.ALL);
        if (user.hasRole("STUDENT")) {
            set.add(NoticeAudience.STUDENTS);
        }
        if (user.hasRole("PARENT")) {
            set.add(NoticeAudience.PARENTS);
        }
        if (user.hasRole("TEACHER")) {
            set.add(NoticeAudience.TEACHERS);
            set.add(NoticeAudience.STAFF);
        }
        if (user.hasRole("EMPLOYEE") || user.hasRole("ACCOUNTANT") || user.hasRole("LIBRARIAN")) {
            set.add(NoticeAudience.STAFF);
        }
        return set;
    }

    /** Notice with its author loaded, for the detail page. */
    @Transactional(readOnly = true)
    public Notice getForView(Long id) {
        return repository.findWithPostedById(id).orElseThrow(() -> new ResourceNotFoundException("Notice", id));
    }

    @Transactional(readOnly = true)
    public NoticeForm formFor(Long id) {
        Notice n = get(id);
        NoticeForm form = new NoticeForm();
        form.setId(n.getId());
        form.setTitle(n.getTitle());
        form.setContent(n.getContent());
        form.setAudience(n.getAudience());
        form.setPublishDate(n.getPublishDate());
        form.setExpiryDate(n.getExpiryDate());
        form.setPinned(n.isPinned());
        form.setNotifyUsers(false);
        return form;
    }

    /** Paged active notices for the given audiences (notice board for non-managers). */
    @Transactional(readOnly = true)
    public Page<Notice> searchActive(String q, Set<NoticeAudience> audiences, Pageable pageable) {
        return repository.searchActiveForAudiences(q, audiences, LocalDate.now(), pageable);
    }

    /** True when the notice is published and not expired today. */
    public boolean isActive(Notice notice) {
        LocalDate today = LocalDate.now();
        return !notice.getPublishDate().isAfter(today)
                && (notice.getExpiryDate() == null || !notice.getExpiryDate().isBefore(today));
    }

    /** Same rules as {@link #audiencesFor(SecurityUser)} but from granted authorities (works for any principal type). */
    public Set<NoticeAudience> audiencesForAuthorities(Collection<? extends GrantedAuthority> authorities) {
        Set<String> roles = authorities == null ? Set.of()
                : authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        if (roles.contains("ROLE_OWNER") || roles.contains("ROLE_PRINCIPAL")) {
            return EnumSet.allOf(NoticeAudience.class);
        }
        EnumSet<NoticeAudience> set = EnumSet.of(NoticeAudience.ALL);
        if (roles.contains("ROLE_STUDENT")) {
            set.add(NoticeAudience.STUDENTS);
        }
        if (roles.contains("ROLE_PARENT")) {
            set.add(NoticeAudience.PARENTS);
        }
        if (roles.contains("ROLE_TEACHER")) {
            set.add(NoticeAudience.TEACHERS);
            set.add(NoticeAudience.STAFF);
        }
        if (roles.contains("ROLE_EMPLOYEE") || roles.contains("ROLE_ACCOUNTANT") || roles.contains("ROLE_LIBRARIAN")) {
            set.add(NoticeAudience.STAFF);
        }
        return set;
    }

    @Transactional
    public Notice save(NoticeForm form) {
        boolean creating = form.getId() == null;
        Notice notice = creating ? new Notice() : get(form.getId());
        notice.setTitle(form.getTitle().trim());
        notice.setContent(form.getContent().trim());
        notice.setAudience(form.getAudience());
        notice.setPublishDate(form.getPublishDate());
        notice.setExpiryDate(form.getExpiryDate());
        notice.setPinned(form.isPinned());
        if (creating) {
            notice.setPostedBy(currentUserService.currentUserReference());
        }
        Notice saved = repository.save(notice);
        auditService.log(creating ? "CREATE" : "UPDATE", "Notice", saved.getId(), saved.getTitle());
        if (creating && form.isNotifyUsers() && !form.getPublishDate().isAfter(LocalDate.now())) {
            notificationService.notifyRoles("New notice: " + saved.getTitle(),
                    abbreviate(saved.getContent(), 200), "/notices/" + saved.getId(), rolesFor(saved.getAudience()));
            emailEvents.announcement(saved, userRepository.findActiveByRoleNames(
                    java.util.Arrays.stream(rolesFor(saved.getAudience())).map(RoleName::authority).toList()));
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Notice notice = get(id);
        repository.delete(notice);
        auditService.log("DELETE", "Notice", id, notice.getTitle());
    }

    private static RoleName[] rolesFor(NoticeAudience audience) {
        return switch (audience) {
            case ALL -> RoleName.values();
            case STUDENTS -> new RoleName[]{RoleName.STUDENT};
            case PARENTS -> new RoleName[]{RoleName.PARENT};
            case TEACHERS -> new RoleName[]{RoleName.TEACHER};
            case STAFF -> new RoleName[]{RoleName.TEACHER, RoleName.ACCOUNTANT, RoleName.LIBRARIAN, RoleName.EMPLOYEE, RoleName.PRINCIPAL};
        };
    }

    private static String abbreviate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
