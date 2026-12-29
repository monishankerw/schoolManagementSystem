package com.school.controller;

import com.school.entity.Notification;
import com.school.entity.User;
import com.school.repository.NotificationRepository;
import com.school.repository.UserRepository;
import com.school.security.SecurityUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasProperty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationControllerIT {

    @Autowired MockMvc mvc;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserRepository userRepository;

    private User account(String username) {
        return userRepository.findByUsernameIgnoreCase(username).orElseThrow();
    }

    private Notification create(User administrator, String link) {
        Notification n = new Notification();
        n.setUser(administrator);
        n.setTitle("Test");
        n.setMessage("Message");
        n.setLink(link);
        return notificationRepository.saveAndFlush(n);
    }

    @Test
    void userCannotMarkAnotherUsersNotification() throws Exception {
        Notification teachers = create(account("teacher"), "/notices/1");
        mvc.perform(post("/notifications/" + teachers.getId() + "/read").with(csrf())
                        .with(user(new SecurityUser(account("parent")))))
                .andExpect(status().isNotFound());
        assertThat(notificationRepository.findById(teachers.getId()).orElseThrow().isSeen()).isFalse();
    }

    @Test
    void localLinkIsFollowedAndNotificationMarkedSeen() throws Exception {
        User teacher = account("teacher");
        Notification n = create(teacher, "/notices/1");
        mvc.perform(post("/notifications/" + n.getId() + "/read").with(csrf()).with(user(new SecurityUser(teacher))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/notices/1"));
        assertThat(notificationRepository.findById(n.getId()).orElseThrow().isSeen()).isTrue();
    }

    @Test
    void externalLinksAreNotFollowed() throws Exception {
        User teacher = account("teacher");
        SecurityUser principal = new SecurityUser(teacher);
        for (String link : new String[]{"https://evil.example.com/x", "//evil.example.com", "/\\evil.example.com"}) {
            Notification n = create(teacher, link);
            mvc.perform(post("/notifications/" + n.getId() + "/read").with(csrf()).with(user(principal)))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/notifications"));
        }
    }

    @Test
    void listShowsOnlyOwnNotificationsAndReadAllWorks() throws Exception {
        User teacher = account("teacher");
        User parent = account("parent");
        long existing = notificationRepository.findByUserIdOrderByCreatedAtDesc(teacher.getId(),
                org.springframework.data.domain.Pageable.unpaged()).getTotalElements();
        create(teacher, null);
        create(teacher, null);
        create(parent, null);
        SecurityUser principal = new SecurityUser(teacher);

        mvc.perform(get("/notifications").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(view().name("notification/list"))
                .andExpect(model().attribute("notifications", hasProperty("totalElements", equalTo(existing + 2))));

        mvc.perform(post("/notifications/read-all").with(csrf()).with(user(principal)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/notifications"));
        assertThat(notificationRepository.countByUserIdAndSeenFalse(teacher.getId())).isZero();
        assertThat(notificationRepository.countByUserIdAndSeenFalse(parent.getId())).isPositive();
    }
}
