package com.school.controller;

import com.school.entity.Student;
import com.school.repository.AdmissionRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudentControllerIT {

    @Autowired MockMvc mvc;
    @Autowired StudentRepository studentRepository;
    @Autowired SectionRepository sectionRepository;
    @Autowired AdmissionRepository admissionRepository;

    private Long section8A() {
        return sectionRepository.findAllWithDetails().stream()
                .filter(s -> s.getSchoolClass().getName().equals("Class 8") && s.getName().equals("A"))
                .findFirst().orElseThrow().getId();
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCanListAndSearch() throws Exception {
        mvc.perform(get("/students").param("q", "rahul"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/list"))
                .andExpect(model().attribute("students", org.hamcrest.Matchers.hasProperty("totalElements",
                        org.hamcrest.Matchers.equalTo(1L))));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminAdmitsStudentWithAdmissionRecord() throws Exception {
        long before = studentRepository.count();
        mvc.perform(post("/students").with(csrf())
                        .param("firstName", "Tanvi").param("lastName", "Gupta")
                        .param("dateOfBirth", "2014-02-10").param("gender", "FEMALE")
                        .param("admissionDate", "2026-06-01").param("sectionId", section8A().toString())
                        .param("status", "ACTIVE").param("fatherName", "Mukesh Gupta").param("parentPhone", "9123456780"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/students/*"));
        assertThat(studentRepository.count()).isEqualTo(before + 1);
        Student s = studentRepository.findAll().stream().filter(x -> x.getFirstName().equals("Tanvi")).findFirst().orElseThrow();
        assertThat(s.getAdmissionNo()).startsWith("ADM2026");
        assertThat(admissionRepository.findByStudentId(s.getId())).isPresent();
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void invalidFormRedisplaysWithErrors() throws Exception {
        mvc.perform(post("/students").with(csrf()).param("firstName", "").param("parentPhone", "123"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/form"))
                .andExpect(model().attributeHasFieldErrors("studentForm", "firstName", "parentPhone", "dateOfBirth", "sectionId"));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotAdmit() throws Exception {
        mvc.perform(post("/students").with(csrf()).param("firstName", "X"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void excelExportReturnsSpreadsheet() throws Exception {
        mvc.perform(get("/students/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("spreadsheetml")));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void createPortalAccountsOnce() throws Exception {
        Student s = studentRepository.findAll().stream().filter(x -> x.getAdmissionNo().equals("ADM202600016")).findFirst().orElseThrow();
        mvc.perform(post("/students/" + s.getId() + "/accounts").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists("createdAccounts"));
    }

    @Autowired com.school.repository.UserRepository users;
    @Autowired com.school.repository.EmailNotificationRepository emails;
    @Autowired com.school.service.UserService userService;

    private java.util.List<String> activationMails() {
        return emails.findAll().stream().filter(m -> m.getTemplateKey() == com.school.entity.enums.EmailTemplateType.ACCOUNT_ACTIVATION)
                .map(com.school.entity.EmailNotification::getRecipientEmail).toList();
    }

    private Student family(String studentEmail, String parentEmail) {
        Student s = studentRepository.findAll().stream().filter(x -> x.getUser() == null && x.getParent() != null
                && x.getParent().getUser() == null).findFirst().orElseThrow();
        s.setEmail(studentEmail);
        s.getParent().setEmail(parentEmail);
        return s;
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void portalLoginsAreMailedAlsoToAnAddressAnotherAccountOwns() throws Exception {
        String taken = "shared@example.test";
        users.findByUsernameIgnoreCase("admin").orElseThrow().setEmail(taken);
        users.flush();
        Student s = family(taken, null);
        mvc.perform(post("/students/" + s.getId() + "/accounts").with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists("mailNotes"));
        org.assertj.core.api.Assertions.assertThat(activationMails()).containsExactly(taken);   // the parent has no address
        org.assertj.core.api.Assertions.assertThat(s.getUser().getEmail()).isNull();
        userService.resendActivation(s.getUser().getId());
        org.assertj.core.api.Assertions.assertThat(activationMails()).containsExactly(taken, taken);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> userService.resendActivation(s.getParent().getUser().getId()))
                .hasMessageContaining("no email address");
        String password = s.getUser().getPassword();
        org.assertj.core.api.Assertions.assertThat(emails.findAll()).noneMatch(m -> m.getTextBody().contains(password));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void aStudentWithoutAddressIsReachedThroughTheParent() throws Exception {
        Student s = family(null, "family@example.test");
        mvc.perform(post("/students/" + s.getId() + "/accounts").with(csrf())).andExpect(status().is3xxRedirection());
        org.assertj.core.api.Assertions.assertThat(activationMails()).containsExactly("family@example.test", "family@example.test");
        org.assertj.core.api.Assertions.assertThat(s.getParent().getUser().getEmail()).isEqualTo("family@example.test");
    }
}
