package com.school.controller;

import com.school.entity.Employee;
import com.school.entity.Student;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.StudentStatus;
import com.school.repository.EmployeeRepository;
import com.school.repository.ParentRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.security.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Default settings: only the owner creates accounts; everyone else signs in to the area of their role. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminCreatesAccountsIT {

    @Autowired MockMvc mvc;
    @Autowired CustomUserDetailsService users;
    @Autowired UserRepository userRepository;
    @Autowired StudentRepository students;
    @Autowired ParentRepository parents;
    @Autowired EmployeeRepository employees;

    private RequestPostProcessor as(String username) {
        return user(users.loadUserByUsername(username));
    }

    /** Creates the login as owner and returns username and temporary password. */
    @SuppressWarnings("unchecked")
    private Map.Entry<String, String> create(String type, Long id, String role) throws Exception {
        var request = post("/users/people/" + type + "/" + id).with(as("admin")).with(csrf());
        if (role != null) {
            request.param("role", role);
        }
        var flash = mvc.perform(request).andExpect(redirectedUrl("/users/people?type=" + type)).andReturn().getFlashMap();
        return ((Map<String, String>) flash.get("createdAccounts")).entrySet().iterator().next();
    }

    private MockHttpSession signIn(Map.Entry<String, String> login, String role, String landing) throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin("/login").user(login.getKey()).password(login.getValue()))
                .andExpect(authenticated().withRoles(role)).andExpect(redirectedUrl("/profile/password?first"))
                .andReturn().getRequest().getSession();
        mvc.perform(get(landing).session(session)).andExpect(redirectedUrl("/profile/password?first"));
        mvc.perform(post("/profile/password").session(session).with(csrf()).param("currentPassword", login.getValue())
                .param("newPassword", "Chosen12345").param("confirmPassword", "Chosen12345")).andExpect(redirectedUrl("/"));
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl(landing));
        return session;
    }

    private void allowed(MockHttpSession s, String... urls) throws Exception {
        for (String url : urls) {
            mvc.perform(get(url).session(s)).andExpect(status().isOk());
        }
    }

    private void refused(MockHttpSession s, String... urls) throws Exception {
        for (String url : urls) {
            mvc.perform(get(url).session(s)).andExpect(status().isForbidden());
        }
    }

    private Student familyWithoutLogins() {
        return students.findAll().stream().filter(s -> s.getStatus() == StudentStatus.ACTIVE && s.getUser() == null
                && s.getParent() != null && s.getParent().getUser() == null).findFirst().orElseThrow();
    }

    private Employee employeeWithoutLogin(boolean teaching) {
        return employees.findAll().stream().filter(e -> e.getStatus() == EmployeeStatus.ACTIVE && e.getUser() == null
                && (e.getEmployeeType() == EmployeeType.TEACHING) == teaching).findFirst().orElseThrow();
    }

    @Test
    void nobodyCanRegisterThemselves() throws Exception {
        Student s = familyWithoutLogins();
        long before = userRepository.count();
        mvc.perform(get("/register")).andExpect(redirectedUrl("/register/request"));
        mvc.perform(post("/register").with(csrf()).param("accountType", "PARENT").param("admissionNo", s.getAdmissionNo())
                .param("parentPhone", s.getParent().getPrimaryPhone()).param("username", "selfmade")
                .param("password", "Webpass123").param("confirmPassword", "Webpass123")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"accountType":"PARENT","admissionNo":"%s","parentPhone":"%s","username":"selfmade",
                 "password":"Webpass123","confirmPassword":"Webpass123"}"""
                .formatted(s.getAdmissionNo(), s.getParent().getPrimaryPhone()))).andExpect(status().isBadRequest());
        mvc.perform(get("/login")).andExpect(model().attribute("registrationEnabled", false))
                .andExpect(model().attribute("requestsEnabled", false));
        // Asking for an account is off too, on the page and through the API.
        mvc.perform(get("/register/request")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/register/request").with(csrf()).param("firstName", "Me")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/api/registration-requests").contentType(MediaType.APPLICATION_JSON).content("""
                {"personType":"EMPLOYEE","firstName":"Me","phone":"9123400096","gender":"MALE","designation":"Clerk",
                 "username":"selfmade","password":"Webpass123","confirmPassword":"Webpass123"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(org.hamcrest.Matchers.containsString("closed")));
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void otherRolesCannotCreateLogins() throws Exception {
        Student s = familyWithoutLogins();
        long before = userRepository.count();
        for (String role : new String[]{"principal", "teacher", "accountant", "librarian", "student", "parent"}) {
            mvc.perform(get("/users/people").with(as(role))).andExpect(status().isForbidden());
            mvc.perform(post("/users/people/STUDENT/" + s.getId()).with(as(role)).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post("/students/" + s.getId() + "/accounts").with(as(role)).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post("/users").with(as(role)).with(csrf()).param("username", "sneaky").param("fullName", "S")
                    .param("password", "Sneaky1234").param("roles", "ROLE_OWNER")).andExpect(status().isForbidden());
        }
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void studentGetsTheStudentPortalOnly() throws Exception {
        Student s = familyWithoutLogins();
        MockHttpSession session = signIn(create("STUDENT", s.getId(), null), "STUDENT", "/portal");
        mvc.perform(get("/portal/attendance").session(session)).andExpect(status().isOk())
                .andExpect(model().attribute("student", s));
        allowed(session, "/portal", "/portal/results", "/portal/timetable");
        refused(session, "/dashboard", "/students", "/fees/pending", "/users", "/salary");
    }

    @Test
    void parentSeesOwnChildren() throws Exception {
        Student s = familyWithoutLogins();
        MockHttpSession session = signIn(create("PARENT", s.getParent().getId(), null), "PARENT", "/portal");
        mvc.perform(get("/portal/fees").param("studentId", s.getId().toString()).session(session)).andExpect(status().isOk());
        Student other = students.findAll().stream()
                .filter(x -> x.getParent() != null && !x.getParent().getId().equals(s.getParent().getId())).findFirst().orElseThrow();
        refused(session, "/portal/fees?studentId=" + other.getId(), "/dashboard", "/students", "/users");
    }

    @Test
    void employeesGetTheirOwnRole() throws Exception {
        MockHttpSession teacher = signIn(create("EMPLOYEE", employeeWithoutLogin(true).getId(), null), "TEACHER", "/dashboard");
        allowed(teacher, "/dashboard", "/attendance/students", "/exams", "/timetable/my");
        refused(teacher, "/users", "/salary", "/fees/pending", "/settings");

        MockHttpSession librarian = signIn(create("EMPLOYEE", employeeWithoutLogin(false).getId(), "LIBRARIAN"),
                "LIBRARIAN", "/dashboard");
        allowed(librarian, "/dashboard", "/library/books");
        refused(librarian, "/users", "/salary", "/fees/pending", "/students");
    }

    @Test
    void employeeRoleCannotBeRaisedToAdministrator() throws Exception {
        long before = userRepository.count();
        mvc.perform(post("/users/people/EMPLOYEE/" + employeeWithoutLogin(false).getId()).with(as("admin")).with(csrf())
                .param("role", "OWNER")).andExpect(status().isUnprocessableEntity());
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void secondLoginForTheSamePersonIsRefused() throws Exception {
        Student s = familyWithoutLogins();
        create("STUDENT", s.getId(), null);
        mvc.perform(post("/users/people/STUDENT/" + s.getId()).with(as("admin")).with(csrf()))
                .andExpect(status().isUnprocessableEntity());
        assertThat(students.findWithoutLogin(s.getAdmissionNo(), org.springframework.data.domain.Pageable.ofSize(5))).isEmpty();
    }

    @Test
    void unlinkedStudentParentOrTeacherLoginIsRefused() throws Exception {
        for (String role : new String[]{"ROLE_STUDENT", "ROLE_PARENT", "ROLE_TEACHER"}) {
            mvc.perform(post("/users").with(as("admin")).with(csrf()).param("username", "loose").param("fullName", "Loose")
                    .param("password", "Loose12345").param("roles", role)).andExpect(status().isUnprocessableEntity());
        }
        assertThat(userRepository.existsByUsernameIgnoreCase("loose")).isFalse();
    }

    @Test
    void administratorSearchesEachList() throws Exception {
        for (String type : new String[]{"STUDENT", "PARENT", "EMPLOYEE"}) {
            mvc.perform(get("/users/people").param("type", type).with(as("admin"))).andExpect(status().isOk());
            mvc.perform(get("/users/people").param("type", type).param("q", "zzzz").with(as("admin"))).andExpect(status().isOk());
        }
        Student s = familyWithoutLogins();
        assertThat(parents.findWithoutLogin(s.getParent().getPrimaryPhone(),
                org.springframework.data.domain.Pageable.ofSize(5)))
                .extracting(p -> p.getId()).contains(s.getParent().getId());
    }
}
