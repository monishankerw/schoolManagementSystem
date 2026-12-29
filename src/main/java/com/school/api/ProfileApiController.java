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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/** The signed-in user's own notifications and password. Email check: /api/auth/otp. */
@RestController
@RequestMapping("/api/profile")
@PreAuthorize("isAuthenticated()")
public class ProfileApiController {

    private final NotificationService notifications;
    private final UserService users;
    private final com.school.service.MediaService media;

    public ProfileApiController(NotificationService notifications, UserService users,
                                com.school.service.MediaService media) {
        this.media = media;
        this.notifications = notifications;
        this.users = users;
    }

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public PageView<NotificationView> notifications(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal SecurityUser user) {
        return PageView.of(notifications.forUser(user.getId(), PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())), NotificationView::of);
    }

    @PostMapping("/notifications/{id}/read")
    public NotificationView read(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user) {
        return NotificationView.of(notifications.markSeen(id, user.getId()));
    }

    @PostMapping("/notifications/read-all")
    public Count readAll(@AuthenticationPrincipal SecurityUser user) {
        return new Count(notifications.markAllSeen(user.getId()));
    }

    @PutMapping
    public ResponseEntity<Void> update(@Valid @RequestBody com.school.dto.ProfileForm form) {
        users.updateOwnProfile(form);
        return ResponseEntity.noContent().build();
    }

    public record Photo(String url) {
    }

    @PostMapping(value = "/photo", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public Photo photo(@org.springframework.web.bind.annotation.RequestPart("file") org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        return new Photo(media.uploadOwnPhoto(file.getBytes(), file.getOriginalFilename()).getUrl());
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/photo")
    public ResponseEntity<Void> removePhoto() {
        media.removeOwnPhoto();
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> password(@Valid @RequestBody PasswordChangeForm form, jakarta.servlet.http.HttpServletRequest request,
                                         jakarta.servlet.http.HttpServletResponse response) {
        com.school.security.SessionPrincipal.replace(users.changeOwnPassword(form), request, response);
        return ResponseEntity.noContent().build();
    }
}
