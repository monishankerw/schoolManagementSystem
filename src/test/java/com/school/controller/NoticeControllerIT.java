package com.school.controller;

import com.school.entity.Notice;
import com.school.entity.enums.NoticeAudience;
import com.school.repository.NoticeRepository;
import com.school.repository.NotificationRepository;
import com.school.repository.UserRepository;
import com.school.security.SecurityUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasProperty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NoticeControllerIT {

    @Autowired MockMvc mvc;
    @Autowired NoticeRepository noticeRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserRepository userRepository;

    private Notice notice(String title) {
        return noticeRepository.findAll().stream().filter(n -> n.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private SecurityUser securityUser(String username) {
        return new SecurityUser(userRepository.findByUsernameIgnoreCase(username).orElseThrow());
    }

    @Test
    @WithMockUser(roles = "PARENT")
    void parentCannotOpenTeachersOnlyNotice() throws Exception {
        Notice staff = notice("Staff meeting");
        assertThat(staff.getAudience()).isEqualTo(NoticeAudience.TEACHERS);
        mvc.perform(get("/notices/" + staff.getId()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/notices/" + notice("Parent-teacher meeting").getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("notice/view"));
    }

    @Test
    void realParentAccountSeesOnlyOwnAudience() throws Exception {
        SecurityUser parent = securityUser("parent");
        mvc.perform(get("/notices/" + notice("Staff meeting").getId()).with(user(parent)))
                .andExpect(status().isForbidden());
        // ALL + PARENTS active notices only
        mvc.perform(get("/notices").with(user(parent)))
                .andExpect(status().isOk())
                .andExpect(view().name("notice/list"))
                .andExpect(model().attribute("canManage", false))
                .andExpect(model().attribute("notices", hasProperty("totalElements", equalTo(2L))));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotCreateNotice() throws Exception {
        mvc.perform(get("/notices/new")).andExpect(status().isForbidden());
        mvc.perform(post("/notices").with(csrf()).param("title", "x").param("content", "y")
                .param("audience", "ALL").param("publishDate", LocalDate.now().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCreatesNoticeAndAudienceIsNotified() throws Exception {
        SecurityUser admin = securityUser("admin");
        long teacherId = userRepository.findByUsernameIgnoreCase("teacher").orElseThrow().getId();
        long before = notificationRepository.countByUserIdAndSeenFalse(teacherId);

        mvc.perform(get("/notices").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("canManage", true))
                .andExpect(model().attribute("notices", hasProperty("totalElements", org.hamcrest.Matchers.greaterThanOrEqualTo(4L))));

        mvc.perform(post("/notices").with(user(admin)).with(csrf())
                        .param("title", "Science exhibition").param("content", "Projects due Friday.")
                        .param("audience", "TEACHERS").param("publishDate", LocalDate.now().toString())
                        .param("notifyUsers", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/notices/*"));

        Notice created = notice("Science exhibition");
        assertThat(created.getAudience()).isEqualTo(NoticeAudience.TEACHERS);
        assertThat(notificationRepository.countByUserIdAndSeenFalse(teacherId)).isEqualTo(before + 1);
        assertThat(notificationRepository.findByUserIdOrderByCreatedAtDesc(teacherId, Pageable.ofSize(1))
                .getContent().get(0).getLink()).isEqualTo("/notices/" + created.getId());
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminValidationErrorsReturnForm() throws Exception {
        mvc.perform(post("/notices").with(csrf()).param("title", "").param("content", "")
                        .param("audience", "ALL").param("publishDate", LocalDate.now().toString())
                        .param("expiryDate", LocalDate.now().minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("notice/form"))
                .andExpect(model().attributeHasFieldErrors("noticeForm", "title", "content", "expiryValid"));
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void principalEditsAndDeletesNotice() throws Exception {
        Notice n = notice("Annual sports day");
        mvc.perform(get("/notices/" + n.getId() + "/edit"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("noticeForm", hasProperty("title", equalTo("Annual sports day"))));
        mvc.perform(post("/notices/" + n.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(noticeRepository.existsById(n.getId())).isFalse();
    }
}
