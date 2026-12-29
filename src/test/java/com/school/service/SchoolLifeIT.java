package com.school.service;

import com.school.entity.enums.Permission;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Homework, leave and documents: who sees and changes what. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SchoolLifeIT {

    private static final byte[] PDF = "%PDF-1.4 test".getBytes();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.school.security.CustomUserDetailsService accounts;
    @Autowired UserRepository users;
    @Autowired jakarta.persistence.EntityManager em;
    @Autowired StudentAttendanceService attendance;

    private RequestPostProcessor as(String username) {
        return user(accounts.loadUserByUsername(username));
    }

    private long id(String sql, Object... args) {
        em.flush();
        Long id = jdbc.queryForObject(sql, Long.class, args);
        return id == null ? 0 : id;
    }

    private long studentOf(String username) {
        return id("select s.id from students s join users u on u.id = s.user_id where u.username = ?", username);
    }

    private long sectionOfStudent() {
        return id("select section_id from students where id = ?", studentOf("student"));
    }

    private long subjectOf(long section) {
        return id("select min(b.id) from subjects b join sections s on s.class_id = b.class_id where s.id = ?", section);
    }

    private org.springframework.test.web.servlet.ResultActions give(String who, long section, long subject, String title) throws Exception {
        return mvc.perform(multipart("/homework").file(new MockMultipartFile("file", "../../task.exe", "text/html", PDF)).with(as(who)).with(csrf())
                .param("sectionId", "" + section).param("subjectId", "" + subject).param("title", title).param("description", "Do it")
                .param("dueDate", LocalDate.now().plusDays(2).toString()));
    }

    @Test
    void homeworkReachesTheFamilyOfThatSectionOnly() throws Exception {
        long section = sectionOfStudent();
        give("principal", section, subjectOf(section), "Page 10").andExpect(redirectedUrl("/homework"));
        long homework = id("select max(id) from homework");
        mvc.perform(get("/portal/homework").with(as("student"))).andExpect(status().isOk())
                .andExpect(model().attribute("homework", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/homework/" + homework + "/file").with(as("student"))).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment"))).andExpect(header().string("Content-Disposition", containsString("task.pdf")))
                .andExpect(header().string("Content-Type", "application/pdf"));
        assertThat(id("select count(*) from notifications n join users u on u.id = n.user_id where u.username = 'student' and n.title like 'Homework%'")).isEqualTo(1);

        long other = id("select min(s.id) from sections s where s.id <> ? and exists (select 1 from subjects b where b.class_id = s.class_id)", section);
        give("principal", other, subjectOf(other), "Not for you").andExpect(redirectedUrl("/homework"));
        mvc.perform(get("/homework/" + id("select max(id) from homework") + "/file").with(as("student"))).andExpect(status().isNotFound());
        mvc.perform(get("/homework").with(as("student"))).andExpect(status().isForbidden());
        mvc.perform(get("/homework").with(as("accountant"))).andExpect(status().isForbidden());
    }

    @Test
    void teachersGiveHomeworkOnlyInTheirSections() throws Exception {
        String own = "select s.id from sections s where s.class_teacher_id = (select t.id from teachers t join employees e on e.id = t.employee_id "
                + "join users u on u.id = e.user_id where u.username = 'teacher') or s.id in (select x.section_id from timetables x where x.teacher_id = "
                + "(select t.id from teachers t join employees e on e.id = t.employee_id join users u on u.id = e.user_id where u.username = 'teacher'))";
        long foreign = id("select min(id) from sections where id not in (" + own + ")");
        long before = id("select count(*) from homework");
        give("teacher", foreign, subjectOf(foreign), "Sneaky").andExpect(status().isOk()).andExpect(model().hasErrors());
        assertThat(id("select count(*) from homework")).isEqualTo(before);
        long mine = id("select min(id) from sections where id in (" + own + ")");
        give("teacher", mine, subjectOf(mine), "Mine").andExpect(redirectedUrl("/homework"));
        long homework = id("select max(id) from homework");
        mvc.perform(get("/homework/" + homework + "/edit").with(as("teacher"))).andExpect(status().isOk());
        give("principal", mine, subjectOf(mine), "From the office");
        mvc.perform(post("/homework/" + id("select max(id) from homework") + "/delete").with(as("teacher")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/homework/" + homework + "/delete").with(as("teacher")).with(csrf())).andExpect(redirectedUrl("/homework"));
        assertThat(id("select count(*) from documents where homework_id = ?", homework)).isZero();
    }

    private org.springframework.test.web.servlet.ResultActions ask(String who, LocalDate from, LocalDate to) throws Exception {
        return mvc.perform(post("/leave").with(as(who)).with(csrf()).param("leaveType", "SICK").param("fromDate", from.toString())
                .param("toDate", to.toString()).param("reason", "Fever"));
    }

    @Test
    void approvedLeaveIsFilledInOnTheAttendanceSheet() throws Exception {
        LocalDate day = LocalDate.now();
        ask("student", day, day.plusDays(1)).andExpect(redirectedUrl("/leave"));
        ask("student", day.plusDays(1), day.plusDays(3)).andExpect(status().isOk()).andExpect(model().hasErrors());   // overlaps
        ask("student", day.plusDays(9), day.plusDays(8)).andExpect(status().isOk()).andExpect(model().hasErrors());
        long request = id("select max(id) from leave_requests");
        mvc.perform(post("/leave/" + request + "/decide").with(as("student")).with(csrf()).param("approve", "true")).andExpect(status().isForbidden());
        mvc.perform(post("/leave/" + request + "/decide").with(as("principal")).with(csrf()).param("approve", "true")).andExpect(redirectedUrl("/leave/requests"));
        em.flush();
        em.clear();
        assertThat(attendance.sheet(sectionOfStudent(), day).getRows()).filteredOn(r -> r.getStudentId().equals(studentOf("student")))
                .allMatch(r -> r.getStatus().name().equals("LEAVE"));
        assertThat(id("select count(*) from notifications n join users u on u.id = n.user_id where u.username in ('student', 'parent') "
                + "and n.title = 'Leave approved'")).isEqualTo(2);
        var again = mvc.perform(post("/leave/" + request + "/decide").with(as("principal")).with(csrf()).param("approve", "false")).andReturn();
        assertThat(again.getFlashMap().get("errorMessage")).isNotNull();
        assertThat(jdbc.queryForObject("select status from leave_requests where id = ?", String.class, request)).isEqualTo("APPROVED");
    }

    @Test
    void nobodyDecidesOrCancelsForOthers() throws Exception {
        ask("employee", LocalDate.now(), LocalDate.now()).andExpect(redirectedUrl("/leave"));
        long request = id("select max(id) from leave_requests");
        mvc.perform(post("/leave/" + request + "/cancel").with(as("student")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/leave/" + request + "/decide").with(as("teacher")).with(csrf()).param("approve", "true")).andExpect(status().isNotFound());
        mvc.perform(post("/leave/" + request + "/decide").with(as("employee")).with(csrf()).param("approve", "true")).andExpect(status().isForbidden());

        ask("teacher", LocalDate.now(), LocalDate.now()).andExpect(redirectedUrl("/leave"));
        long own = id("select max(id) from leave_requests");
        mvc.perform(post("/leave/" + own + "/decide").with(as("teacher")).with(csrf()).param("approve", "true"));
        assertThat(jdbc.queryForObject("select status from leave_requests where id = ?", String.class, own)).isEqualTo("PENDING");
        mvc.perform(post("/leave/" + request + "/cancel").with(as("employee")).with(csrf())).andExpect(redirectedUrl("/leave"));
    }

    @Test
    void documentsAreSeenByTheOfficeAndTheirOwner() throws Exception {
        long student = studentOf("student");
        mvc.perform(multipart("/documents").file(new MockMultipartFile("file", "x.pdf", "application/pdf", "<html>".getBytes()))
                .param("studentId", "" + student).param("title", "Fake").with(as("principal")).with(csrf()));
        assertThat(id("select count(*) from documents")).isZero();
        mvc.perform(multipart("/documents").file(new MockMultipartFile("file", "birth.pdf", "application/pdf", PDF))
                .param("studentId", "" + student).param("title", "Birth certificate").with(as("principal")).with(csrf())).andExpect(redirectedUrl("/students/" + student));
        long document = id("select max(id) from documents");
        for (String who : new String[]{"admin", "principal", "student", "parent"}) {
            mvc.perform(get("/documents/" + document + "/file").with(as(who))).andExpect(status().isOk());
        }
        for (String who : new String[]{"teacher", "accountant", "employee"}) {
            mvc.perform(get("/documents/" + document + "/file").with(as(who))).andExpect(status().isNotFound());
            mvc.perform(post("/documents/" + document + "/delete").with(as(who)).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(get("/students/" + student).with(as("principal"))).andExpect(model().attributeExists("documents"));
        mvc.perform(get("/students/" + student).with(as("teacher"))).andExpect(model().attributeDoesNotExist("documents"));
        mvc.perform(post("/documents/" + document + "/delete").with(as("admin")).with(csrf())).andExpect(redirectedUrl("/documents"));
        assertThat(id("select count(*) from document_contents")).isZero();
    }

    @Test
    void theNewAreasCanBeSwitchedOffToo() {
        assertThat(Permission.valueOf("HOMEWORK").isAvailableTo(com.school.entity.enums.RoleName.TEACHER)).isTrue();
        assertThat(Permission.valueOf("DOCUMENTS").isAvailableTo(com.school.entity.enums.RoleName.SUPER_ADMIN)).isFalse();
    }
}
