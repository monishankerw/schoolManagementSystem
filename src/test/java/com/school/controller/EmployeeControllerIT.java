package com.school.controller;

import com.school.entity.Employee;
import com.school.entity.enums.EmployeeType;
import com.school.repository.EmployeeRepository;
import com.school.repository.TeacherRepository;
import org.hamcrest.Matchers;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmployeeControllerIT {

    @Autowired MockMvc mvc;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired TeacherRepository teacherRepository;

    private Employee byCode(String code) {
        return employeeRepository.findAll().stream().filter(e -> e.getEmployeeCode().equals(code)).findFirst().orElseThrow();
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void listWithFiltersAndSort() throws Exception {
        mvc.perform(get("/employees").param("type", "NON_TEACHING").param("sort", "employeeCode,desc"))
                .andExpect(status().isOk())
                .andExpect(view().name("employee/list"))
                .andExpect(model().attribute("employees", Matchers.hasProperty("totalElements", Matchers.equalTo(2L))));
        mvc.perform(get("/employees").param("q", "verma"))
                .andExpect(model().attribute("employees", Matchers.hasProperty("totalElements", Matchers.equalTo(1L))));
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void viewProfile() throws Exception {
        Employee e = byCode("EMP-0001");
        mvc.perform(get("/employees/" + e.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("employee/view"))
                .andExpect(model().attributeExists("employee", "teacher", "salaryStructure"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void exportExcel() throws Exception {
        mvc.perform(get("/employees/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void createTeacherGeneratesCodeAndTeacherRow() throws Exception {
        long teachers = teacherRepository.count();
        mvc.perform(post("/employees").with(csrf())
                        .param("firstName", "Neha").param("lastName", "Joshi").param("gender", "FEMALE")
                        .param("phone", "9876500011").param("email", "neha.joshi@example.com")
                        .param("designation", "TGT Mathematics").param("employeeType", "TEACHING")
                        .param("joiningDate", "2026-07-01").param("status", "ACTIVE")
                        .param("qualification", "M.Sc., B.Ed.").param("specialization", "Mathematics")
                        .param("experienceYears", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/employees/*"));
        Employee e = employeeRepository.findAll().stream().filter(x -> "Neha".equals(x.getFirstName())).findFirst().orElseThrow();
        assertThat(e.getEmployeeCode()).matches("EMP-\\d{4}");
        assertThat(teacherRepository.count()).isEqualTo(teachers + 1);
        assertThat(teacherRepository.findByEmployeeId(e.getId())).get()
                .extracting("specialization").isEqualTo("Mathematics");
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void duplicateCodeRejected() throws Exception {
        long before = employeeRepository.count();
        mvc.perform(post("/employees").with(csrf())
                        .param("employeeCode", "EMP-0001")
                        .param("firstName", "Dup").param("gender", "MALE").param("phone", "9876500012")
                        .param("designation", "Clerk").param("employeeType", "NON_TEACHING")
                        .param("joiningDate", "2026-07-01").param("status", "ACTIVE"))
                .andExpect(status().is4xxClientError());
        assertThat(employeeRepository.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void invalidFormRedisplays() throws Exception {
        mvc.perform(post("/employees").with(csrf()).param("firstName", "").param("phone", "12"))
                .andExpect(status().isOk())
                .andExpect(view().name("employee/form"))
                .andExpect(model().attributeHasFieldErrors("employeeForm", "firstName", "phone", "designation",
                        "gender", "joiningDate"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void changingClassTeacherToNonTeachingIsBlocked() throws Exception {
        Employee e = byCode("EMP-0001");   // class teacher of Class 8 A
        mvc.perform(post("/employees/" + e.getId()).with(csrf())
                        .header("Referer", "http://localhost/employees/" + e.getId() + "/edit")
                        .param("employeeCode", "EMP-0001").param("firstName", "Anita").param("lastName", "Verma")
                        .param("gender", "FEMALE").param("phone", "9810000001")
                        .param("email", "anita.verma@smartschool.example").param("designation", "Coordinator")
                        .param("employeeType", "NON_TEACHING").param("joiningDate", "2015-06-01").param("status", "ACTIVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertThat(employeeRepository.findById(e.getId()).orElseThrow().getEmployeeType()).isEqualTo(EmployeeType.TEACHING);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminCreatesLoginOnceAndDeletesEmployee() throws Exception {
        Employee e = byCode("EMP-0002");
        mvc.perform(post("/employees/" + e.getId() + "/create-login").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/employees/" + e.getId()))
                .andExpect(flash().attributeExists("createdAccounts"));
        assertThat(employeeRepository.findWithUserById(e.getId()).orElseThrow().getUser()).isNotNull();

        Employee librarian = byCode("EMP-0008");
        mvc.perform(post("/employees/" + librarian.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/employees"));
        assertThat(employeeRepository.findById(librarian.getId())).isEmpty();
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotAccessEmployees() throws Exception {
        mvc.perform(get("/employees")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantCannotWrite() throws Exception {
        mvc.perform(get("/employees/new")).andExpect(status().isForbidden());
        Employee e = byCode("EMP-0003");
        mvc.perform(post("/employees/" + e.getId() + "/delete").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void principalCannotDeleteOrCreateLogin() throws Exception {
        Employee e = byCode("EMP-0003");
        mvc.perform(post("/employees/" + e.getId() + "/delete").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/employees/" + e.getId() + "/create-login").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherDirectoryAndDetail() throws Exception {
        mvc.perform(get("/teachers").param("q", "anita"))
                .andExpect(status().isOk())
                .andExpect(view().name("teacher/list"))
                .andExpect(model().attribute("teachers", Matchers.hasProperty("totalElements", Matchers.equalTo(1L))));
        Long teacherId = teacherRepository.findByEmployeeId(byCode("EMP-0001").getId()).orElseThrow().getId();
        mvc.perform(get("/teachers/" + teacherId))
                .andExpect(status().isOk())
                .andExpect(view().name("teacher/view"))
                .andExpect(model().attribute("sections", Matchers.hasSize(1)))
                .andExpect(model().attribute("weeklyPeriods", Matchers.greaterThan(0)));
    }
}
