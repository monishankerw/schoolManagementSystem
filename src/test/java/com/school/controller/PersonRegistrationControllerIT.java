package com.school.controller;

import com.school.entity.Student;
import com.school.repository.EmployeeRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** The owner registers people and their logins in one step. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PersonRegistrationControllerIT {

    private static final String PHONE = "9123400077";

    @Autowired MockMvc mvc;
    @Autowired StudentRepository students;
    @Autowired EmployeeRepository employees;
    @Autowired SectionRepository sections;
    @Autowired UserRepository users;

    private ResultActions send(String type, String... fields) throws Exception {
        var request = post("/users/register/" + type).with(user("office").roles("OWNER")).with(csrf());
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        return mvc.perform(request);
    }

    private ResultActions student(String admissionNo, String username, String password, boolean parentLogin) throws Exception {
        return send("student", "firstName", "Reg", "lastName", "Child", "gender", "MALE", "dateOfBirth", "2015-05-05",
                "sectionId", sections.findAll().get(0).getId().toString(), "admissionDate", LocalDate.now().toString(),
                "admissionNo", admissionNo, "fatherName", "Reg Father", "parentPhone", PHONE,
                "username", username, "password", password, "parentLogin", String.valueOf(parentLogin));
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> logins(ResultActions r) throws Exception {
        return (Map<String, String>) r.andExpect(status().is3xxRedirection()).andReturn().getFlashMap().get("createdAccounts");
    }

    private void signsIn(String username, String password, String role, String landing) throws Exception {
        mvc.perform(formLogin("/login").user(username).password(password))
                .andExpect(authenticated().withRoles(role)).andExpect(redirectedUrl("/profile/password?first"));
    }

    @Test
    void formsOpen() throws Exception {
        for (String type : List.of("STUDENT", "PARENT", "TEACHER", "EMPLOYEE", "PRINCIPAL", "OWNER")) {
            mvc.perform(get("/users/register").param("type", type).with(user("office").roles("OWNER"))).andExpect(status().isOk()).andExpect(view().name("user/register"));
        }
    }

    @Test
    void studentAndParentAreSavedWithLogins() throws Exception {
        Map<String, String> created = logins(student("REG-1", "", "", true));
        assertThat(created).containsOnlyKeys("reg-1", "p" + PHONE);
        Student s = students.findByAdmissionNoForUpdate("REG-1").orElseThrow();
        assertThat(s.getUser().getUsername()).isEqualTo("reg-1");
        assertThat(s.getParent().getUser().getUsername()).isEqualTo("p" + PHONE);
        signsIn("reg-1", created.get("reg-1"), "STUDENT", "/portal");
        signsIn("p" + PHONE, created.get("p" + PHONE), "PARENT", "/portal");

        // A brother or sister joins the same family: the parent keeps the login.
        assertThat(logins(student("REG-2", "", "", true))).containsOnlyKeys("reg-2");
    }

    @Test
    void chosenPasswordIsNeverShown() throws Exception {
        Map<String, String> created = logins(student("REG-3", "chosen.child", "Chosen1234", false));
        assertThat(created).hasSize(1).containsEntry("chosen.child", null);
        signsIn("chosen.child", "Chosen1234", "STUDENT", "/portal");
    }

    @Test
    void parentOfAdmittedStudent() throws Exception {
        logins(student("REG-4", "", "", false));
        send("parent", "childAdmissionNo", "REG-4", "parentPhone", "9123400078", "fatherName", "Someone Else")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
        send("parent", "childAdmissionNo", "NOPE-1", "parentPhone", PHONE, "fatherName", "Reg Father")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
        logins(send("parent", "childAdmissionNo", "REG-4", "parentPhone", PHONE, "fatherName", "Reg Father",
                "username", "reg.father", "password", "Father1234"));
        signsIn("reg.father", "Father1234", "PARENT", "/portal");
        send("parent", "childAdmissionNo", "REG-4", "parentPhone", PHONE, "fatherName", "Reg Father")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
    }

    private ResultActions employee(String type, String role, String username) throws Exception {
        return send("employee", "firstName", "Reg", "gender", "FEMALE", "phone", "9123400079", "designation", "Staff",
                "joiningDate", LocalDate.now().toString(), "employeeType", type, "loginRole", role,
                "username", username, "password", "Staff12345");
    }

    @Test
    void employeeGetsTheRightRole() throws Exception {
        logins(employee("TEACHING", "ACCOUNTANT", "reg.teacher"));   // teaching staff are always teachers
        signsIn("reg.teacher", "Staff12345", "TEACHER", "/dashboard");
        logins(employee("NON_TEACHING", "ACCOUNTANT", "reg.accounts"));
        signsIn("reg.accounts", "Staff12345", "ACCOUNTANT", "/dashboard");
        employee("NON_TEACHING", "", "reg.none").andExpect(status().isOk()).andExpect(model().hasErrors());
        assertThat(users.existsByUsernameIgnoreCase("reg.none")).isFalse();
    }

    @Test
    void principalAndAdministratorGetTheirRole() throws Exception {
        assertThat(logins(send("principal", "fullName", "Reg Head", "username", "reg.head", "password", "Head12345",
                "email", "reg.head@example.com"))).containsEntry("reg.head", null);
        signsIn("reg.head", "Head12345", "PRINCIPAL", "/dashboard");
        String password = logins(send("owner", "fullName", "Reg Admin", "username", "reg.admin")).get("reg.admin");
        signsIn("reg.admin", password, "OWNER", "/dashboard");
        send("owner", "fullName", "Again", "username", "reg.admin").andExpect(status().isOk()).andExpect(model().hasErrors());
        send("owner", "fullName", "Same Mail", "username", "reg.other", "email", "reg.head@example.com")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
        send("principal", "fullName", "", "username", "").andExpect(status().isOk()).andExpect(model().hasErrors());
    }

    @Test
    void passwordMustBeTypedTwiceTheSame() throws Exception {
        send("owner", "fullName", "Twice", "username", "reg.twice", "password", "Twice12345", "confirmPassword", "Other12345")
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("registerForm", "passwordConfirmed"));
        send("owner", "fullName", "Twice", "username", "reg.twice", "password", "Twice12345", "confirmPassword", "")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
        send("owner", "fullName", "Twice", "username", "reg.twice", "password", "", "confirmPassword", "Twice12345")
                .andExpect(status().isOk()).andExpect(model().hasErrors());
        assertThat(users.existsByUsernameIgnoreCase("reg.twice")).isFalse();
        logins(send("owner", "fullName", "Twice", "username", "reg.twice", "password", "Twice12345", "confirmPassword", "Twice12345"));
        assertThat(logins(send("owner", "fullName", "Blank", "username", "reg.blank", "password", "", "confirmPassword", ""))
                .get("reg.blank")).isNotBlank();
        assertThat(users.existsByUsernameIgnoreCase("reg.twice")).isTrue();
    }

    /** Runs without a surrounding transaction, so the rollback is the application's own. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void nothingIsSavedWhenTheLoginIsRefused() throws Exception {
        long studentCount = students.count();
        long employeeCount = employees.count();
        student("REG-5", "admin", "Chosen1234", true).andExpect(status().isOk()).andExpect(model().hasErrors());
        employee("TEACHING", "", "admin").andExpect(status().isOk()).andExpect(model().hasErrors());
        employee("NON_TEACHING", "OWNER", "reg.boss").andExpect(status().isOk()).andExpect(model().hasErrors());
        student("REG-6", "", "weak", true).andExpect(status().isOk()).andExpect(model().hasErrors());
        assertThat(students.count()).isEqualTo(studentCount);
        assertThat(employees.count()).isEqualTo(employeeCount);
        assertThat(users.existsByUsernameIgnoreCase("reg.boss")).isFalse();
    }

    @Test
    void onlyTheAdministratorRegisters() throws Exception {
        long before = users.count();
        for (String role : List.of("PRINCIPAL", "TEACHER", "ACCOUNTANT", "LIBRARIAN", "STUDENT", "PARENT")) {
            mvc.perform(get("/users/register").with(user("x").roles(role))).andExpect(status().isForbidden());
            for (String type : List.of("student", "parent", "employee", "principal", "owner")) {
                mvc.perform(post("/users/register/" + type).with(user("x").roles(role)).with(csrf())).andExpect(status().isForbidden());
            }
        }
        assertThat(users.count()).isEqualTo(before);
    }
}
