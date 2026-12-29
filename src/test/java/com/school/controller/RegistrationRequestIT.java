package com.school.controller;

import com.school.entity.Employee;
import com.school.entity.RegistrationRequest;
import com.school.entity.Student;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.RequestStatus;
import com.school.entity.enums.StudentStatus;
import com.school.repository.EmployeeRepository;
import com.school.repository.RegistrationRequestRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import com.school.security.RateLimiter;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** People register themselves; the login exists only after the owner approves. */
@SpringBootTest(properties = {"app.registration.requests-enabled=true",
        "spring.datasource.url=jdbc:h2:mem:requests;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RegistrationRequestIT {

    private static final String PASSWORD = "Myself1234";

    @Autowired MockMvc mvc;
    @Autowired RegistrationRequestRepository requests;
    @Autowired StudentRepository students;
    @Autowired EmployeeRepository employees;
    @Autowired UserRepository users;
    @Autowired RateLimiter rateLimiter;
    @Autowired com.school.security.CustomUserDetailsService accounts;

    @BeforeEach
    void resetLimits() {
        rateLimiter.reset();
    }

    private Student family() {
        return students.findAll().stream().filter(s -> s.getStatus() == StudentStatus.ACTIVE && s.getUser() == null
                && s.getParent() != null && s.getParent().getUser() == null).findFirst().orElseThrow();
    }

    private ResultActions ask(String type, String username, String... more) throws Exception {
        var request = post("/register/request").with(csrf()).param("personType", type).param("firstName", "My")
                .param("lastName", "Self").param("username", username).param("password", PASSWORD)
                .param("confirmPassword", PASSWORD);
        for (int i = 0; i < more.length; i += 2) {
            request.param(more[i], more[i + 1]);
        }
        return mvc.perform(request);
    }

    private Long sent(ResultActions r, String username) throws Exception {
        r.andExpect(redirectedUrl("/login?requested"));
        return requests.findAll().stream().filter(x -> x.getUsername().equals(username)).findFirst().orElseThrow().getId();
    }

    private ResultActions decide(Long id, String action, String role) throws Exception {
        var request = post("/users/requests/" + id + "/" + action).with(user(accounts.loadUserByUsername("admin"))).with(csrf());
        if (role != null) {
            request.param("role", role);
        }
        return mvc.perform(request).andExpect(redirectedUrl("/users/requests"));
    }

    private void approved(Long id, String role) throws Exception {
        decide(id, "approve", role).andExpect(flash().attributeExists("successMessage"));
        RegistrationRequest r = requests.findById(id).orElseThrow();
        assertThat(r.getStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(r.getPasswordHash()).isNull();
        assertThat(r.getDecidedBy()).isEqualTo("admin");
    }

    private void refused(Long id, String role) throws Exception {
        decide(id, "approve", role).andExpect(flash().attributeExists("errorMessage"));
    }

    private void cannotSignIn(String username) throws Exception {
        mvc.perform(formLogin("/login").user(username).password(PASSWORD)).andExpect(unauthenticated());
    }

    private void signsIn(String username, String role, String landing) throws Exception {
        mvc.perform(formLogin("/login").user(username).password(PASSWORD))
                .andExpect(authenticated().withRoles(role)).andExpect(redirectedUrl(landing));
    }

    @Test
    void pagesOpen() throws Exception {
        mvc.perform(get("/register")).andExpect(redirectedUrl("/register/request"));
        mvc.perform(get("/register/request")).andExpect(status().isOk()).andExpect(view().name("register-request"));
        mvc.perform(get("/login")).andExpect(model().attribute("requestsEnabled", true));
    }

    @Test
    void studentSignsInOnlyAfterApproval() throws Exception {
        Student s = family();
        Long id = sent(ask("STUDENT", "my.student", "phone", "9123400088", "admissionNo", s.getAdmissionNo(),
                "dateOfBirth", s.getDateOfBirth().toString()), "my.student");
        assertThat(requests.findById(id).orElseThrow().getPasswordHash()).isNotEqualTo(PASSWORD);
        cannotSignIn("my.student");
        mvc.perform(get("/users/requests").with(user(accounts.loadUserByUsername("admin")))).andExpect(status().isOk())
                .andExpect(model().attribute("requests", Matchers.iterableWithSize(1)));
        mvc.perform(get("/users").with(user(accounts.loadUserByUsername("admin")))).andExpect(model().attribute("pendingRequests", 1L));
        approved(id, "OWNER");   // a role sent for a student changes nothing
        assertThat(students.findById(s.getId()).orElseThrow().getUser().getUsername()).isEqualTo("my.student");
        signsIn("my.student", "STUDENT", "/portal");
        refused(id, null);       // decided only once
    }

    @Test
    void parentMustUseTheRegisteredMobile() throws Exception {
        Student s = family();
        Long wrong = sent(ask("PARENT", "not.parent", "phone", "9123400088", "admissionNo", s.getAdmissionNo()), "not.parent");
        refused(wrong, null);
        cannotSignIn("not.parent");
        Long id = sent(ask("PARENT", "my.parent", "phone", s.getParent().getPrimaryPhone(),
                "admissionNo", s.getAdmissionNo()), "my.parent");
        approved(id, null);
        signsIn("my.parent", "PARENT", "/portal");
        Long second = sent(ask("PARENT", "my.parent2", "phone", s.getParent().getPrimaryPhone(),
                "admissionNo", s.getAdmissionNo()), "my.parent2");
        refused(second, null);   // the family already has a login
    }

    @Test
    void wrongDetailsAreNotRevealedToTheVisitorAndCannotBeApproved() throws Exception {
        Student s = family();
        Long birth = sent(ask("STUDENT", "wrong.birth", "phone", "9123400088", "admissionNo", s.getAdmissionNo(),
                "dateOfBirth", s.getDateOfBirth().minusDays(1).toString()), "wrong.birth");
        Long unknown = sent(ask("STUDENT", "wrong.number", "phone", "9123400088", "admissionNo", "NOPE-1",
                "dateOfBirth", "2015-01-01"), "wrong.number");
        refused(birth, null);
        refused(unknown, null);
        assertThat(users.existsByUsernameIgnoreCase("wrong.birth")).isFalse();
        assertThat(users.existsByUsernameIgnoreCase("wrong.number")).isFalse();
    }

    @Test
    void newEmployeeGetsTheRoleTheAdministratorPicks() throws Exception {
        Long id = sent(ask("EMPLOYEE", "my.clerk", "phone", "9123400089", "designation", "Clerk", "gender", "FEMALE"), "my.clerk");
        refused(id, null);
        refused(id, "OWNER");
        refused(id, "PRINCIPAL");
        approved(id, "ACCOUNTANT");
        signsIn("my.clerk", "ACCOUNTANT", "/dashboard");
        Long teacher = sent(ask("EMPLOYEE", "my.teacher", "phone", "9123400090", "designation", "Teacher", "gender", "MALE"), "my.teacher");
        approved(teacher, "TEACHER");
        signsIn("my.teacher", "TEACHER", "/dashboard");
        assertThat(employees.findByPhoneIn(List.of("9123400090")).get(0).getEmployeeType()).isEqualTo(EmployeeType.TEACHING);
    }

    @Test
    void employeeOnRecordIsLinkedNotDuplicated() throws Exception {
        Employee e = employees.findAll().stream().filter(x -> x.getUser() == null && x.getStatus() == EmployeeStatus.ACTIVE
                && employees.findByPhoneIn(List.of(x.getPhone())).size() == 1).findFirst().orElseThrow();
        long before = employees.count();
        Long id = sent(ask("EMPLOYEE", "on.record", "phone", e.getPhone(), "designation", "Staff", "gender", "MALE"), "on.record");
        approved(id, "LIBRARIAN");
        assertThat(employees.count()).isEqualTo(before);
        assertThat(employees.findById(e.getId()).orElseThrow().getUser().getUsername()).isEqualTo("on.record");
    }

    @Test
    void rejectedRequestNeverBecomesALogin() throws Exception {
        Long id = sent(ask("EMPLOYEE", "no.thanks", "phone", "9123400089", "designation", "Clerk", "gender", "MALE"), "no.thanks");
        decide(id, "reject", null).andExpect(flash().attributeExists("successMessage"));
        assertThat(requests.findById(id).orElseThrow().getPasswordHash()).isNull();
        refused(id, "TEACHER");
        cannotSignIn("no.thanks");
    }

    @Test
    void incompleteOrTakenRequestsAreRefused() throws Exception {
        ask("STUDENT", "x.one", "phone", "9123400088").andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("requestForm", "admissionNoGiven", "dateOfBirthGiven"));
        ask("EMPLOYEE", "x.two", "phone", "9123400088").andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("requestForm", "designationGiven", "genderGiven"));
        String[] clerk = {"phone", "9123400089", "designation", "Clerk", "gender", "MALE"};
        ask("EMPLOYEE", "admin", clerk).andExpect(status().isOk()).andExpect(model().attributeExists("requestError"));
        sent(ask("EMPLOYEE", "x.three", clerk), "x.three");
        ask("EMPLOYEE", "X.Three", clerk).andExpect(status().isOk()).andExpect(model().attributeExists("requestError"));
        assertThat(requests.count()).isEqualTo(1);
    }

    @Test
    void onlyTheAdministratorDecides() throws Exception {
        Long id = sent(ask("EMPLOYEE", "wait.here", "phone", "9123400089", "designation", "Clerk", "gender", "MALE"), "wait.here");
        for (String role : List.of("PRINCIPAL", "TEACHER", "ACCOUNTANT", "LIBRARIAN", "STUDENT", "PARENT")) {
            mvc.perform(get("/users/requests").with(user("x").roles(role))).andExpect(status().isForbidden());
            for (String action : List.of("approve", "reject")) {
                mvc.perform(post("/users/requests/" + id + "/" + action).param("role", "TEACHER")
                        .with(user("x").roles(role)).with(csrf())).andExpect(status().isForbidden());
            }
        }
        mvc.perform(post("/users/requests/" + id + "/approve").param("role", "TEACHER").with(csrf()))
                .andExpect(status().is3xxRedirection());   // not signed in: sent to the sign-in page
        assertThat(requests.findById(id).orElseThrow().getStatus()).isEqualTo(RequestStatus.PENDING);
        cannotSignIn("wait.here");
    }

    @Test
    void floodingIsStopped() throws Exception {
        String[] clerk = {"phone", "9123400089", "designation", "Clerk", "gender", "MALE"};
        for (int i = 0; i < 10; i++) {
            sent(ask("EMPLOYEE", "flood" + i, clerk), "flood" + i);
        }
        ask("EMPLOYEE", "flood10", clerk).andExpect(status().isOk()).andExpect(model().attributeExists("requestError"));
        assertThat(requests.count()).isEqualTo(10);
    }
}
