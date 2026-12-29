package com.school.controller;

import com.school.entity.Student;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = "app.registration.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RegistrationControllerIT {

    @Autowired MockMvc mvc;
    @Autowired StudentRepository studentRepository;
    @Autowired UserRepository userRepository;

    private Student unlinkedStudent() {
        return studentRepository.findAll().stream()
                .filter(s -> s.getUser() == null && s.getParent() != null && s.getParent().getUser() == null)
                .findFirst().orElseThrow();
    }

    @Test
    void registrationPageIsPublic() throws Exception {
        mvc.perform(get("/register")).andExpect(status().isOk()).andExpect(view().name("register"));
    }

    @Test
    void parentRegistersThroughTheWebAndCanSignIn() throws Exception {
        Student s = unlinkedStudent();
        mvc.perform(post("/register").with(csrf())
                        .param("accountType", "PARENT").param("admissionNo", s.getAdmissionNo())
                        .param("parentPhone", s.getParent().getPrimaryPhone())
                        .param("username", "webparent").param("password", "Webpass123").param("confirmPassword", "Webpass123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));
        assertThat(userRepository.findByUsernameIgnoreCase("webparent")).isPresent();
        mvc.perform(formLogin("/login").user("webparent").password("Webpass123"))
                .andExpect(authenticated().withRoles("PARENT"))
                .andExpect(redirectedUrl("/portal"));
    }

    @Test
    void mismatchRedisplaysFormWithoutCreatingAccount() throws Exception {
        Student s = unlinkedStudent();
        mvc.perform(post("/register").with(csrf())
                        .param("accountType", "STUDENT").param("admissionNo", s.getAdmissionNo())
                        .param("dateOfBirth", "2000-01-01")
                        .param("username", "webstudent").param("password", "Webpass123").param("confirmPassword", "Webpass123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeExists("registrationError"));
        assertThat(userRepository.findByUsernameIgnoreCase("webstudent")).isEmpty();
    }

    @Test
    void parentMustGivePhone() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("accountType", "PARENT").param("admissionNo", "ADM202600001")
                        .param("username", "nophone").param("password", "Webpass123").param("confirmPassword", "Webpass123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("registrationForm", "verificationProvided"));
    }

    @Test
    void webRegistrationRequiresCsrf() throws Exception {
        mvc.perform(post("/register").param("username", "x")).andExpect(status().isForbidden());
    }
}
