package com.school.service;

import com.school.repository.BulkSaveRepository;
import com.school.entity.Notification;
import com.school.entity.User;
import com.school.entity.enums.RoleName;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.NotificationRepository;
import com.school.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/** In-app notifications shown in the navbar bell. */
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserRepository userRepository;
    private final BulkSaveRepository bulkSave;

    public NotificationService(NotificationRepository repository, UserRepository userRepository,
                               BulkSaveRepository bulkSave) {
        this.bulkSave = bulkSave;
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return repository.countByUserIdAndSeenFalse(userId);
    }

    @Transactional(readOnly = true)
    public Page<Notification> forUser(Long userId, Pageable pageable) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    @Transactional
    public void notify(User user, String title, String message, String link) {
        if (user == null) {
            return;
        }
        repository.save(create(user, title, message, link));
    }

    /** An unsaved notification, to be saved together with others through {@link BulkSaveRepository}. */
    public Notification create(User user, String title, String message, String link) {
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(truncate(title, 150));
        n.setMessage(truncate(message, 500));
        n.setLink(link);
        return n;
    }

    /** Sends the same notification to every active user holding any of the given roles. */
    @Transactional
    public int notifyRoles(String title, String message, String link, RoleName... roles) {
        List<String> names = Arrays.stream(roles).map(RoleName::authority).toList();
        List<User> users = userRepository.findActiveByRoleNames(names);
        bulkSave.saveNotifications(users.stream().map(u -> create(u, title, message, link)).toList());
        return users.size();
    }

    @Transactional
    public Notification markSeen(Long id, Long userId) {
        Notification n = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
        n.setSeen(true);
        return n;
    }

    @Transactional
    public int markAllSeen(Long userId) {
        return repository.markAllSeen(userId);
    }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }
}
