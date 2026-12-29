package com.school.controller;

import com.school.repository.AcademicYearRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Academics (classes, subjects), users, settings, audit and dashboard. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminControllerIT {

    @Autowired MockMvc mvc;
    @Autowired SchoolClassRepository classRepository;
    @Autowired UserRepository userRepository;
    @Autowired AcademicYearRepository yearRepository;

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void dashboardShowsStats() throws Exception {
        mvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(model().attributeExists("stats", "feeChart", "classChart", "attendanceChart", "recentAdmissions"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminCreatesUser() throws Exception {
        mvc.perform(post("/users").with(csrf()).param("username", "office1").param("fullName", "Office One")
                        .param("password", "Office1234").param("enabled", "true").param("roles", "ROLE_ACCOUNTANT"))
                .andExpect(status().is3xxRedirection());
        assertThat(userRepository.findByUsernameIgnoreCase("office1")).isPresent()
                .get().extracting(u -> u.getPassword().startsWith("$2")).isEqualTo(true);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void newUserNeedsPassword() throws Exception {
        mvc.perform(post("/users").with(csrf()).param("username", "office2").param("fullName", "Office Two")
                        .param("roles", "ROLE_TEACHER"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("userForm", "password"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void academicYearSwitch() throws Exception {
        mvc.perform(post("/settings/years").with(csrf()).param("name", "2027-28").param("startDate", "2027-04-01")
                        .param("endDate", "2028-03-31").param("current", "true"))
                .andExpect(status().is3xxRedirection());
        assertThat(yearRepository.findFirstByCurrentTrue()).get().extracting("name").isEqualTo("2027-28");
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void settingsAndAuditPagesRender() throws Exception {
        mvc.perform(get("/settings")).andExpect(status().isOk()).andExpect(view().name("settings/index"));
        mvc.perform(get("/audit")).andExpect(status().isOk()).andExpect(view().name("audit/list"));
    }
}
