package com.school.tenancy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Schools, colleges and coaching centres side by side in one installation. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:institution_types;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1", "app.schools.fallback-id=0"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InstitutionTypeIT {

    private static final String PASSWORD = "Centre12345";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired SchoolDirectory schools;

    @BeforeEach
    void oneOfEach() throws Exception {
        if (schools.byCode("COL-1").isEmpty()) {
            add("COL-1", "City College", "COLLEGE");
            add("COACH-1", "Rank Coaching", "COACHING");
        }
    }

    private void add(String code, String name, String type) throws Exception {
        mvc.perform(post("/admin/schools").session(login("PLATFORM", "superadmin", "Owner@12345")).with(csrf()).param("type", type)
                .param("name", name).param("code", code).param("state", "Bihar").param("adminName", "Head")
                .param("adminUsername", "admin").param("adminPassword", "First12345")).andExpect(redirectedUrl("/admin/schools"));
        MockHttpSession first = (MockHttpSession) mvc.perform(post("/login").with(csrf()).param("school", code).param("username", "admin")
                .param("password", "First12345")).andExpect(redirectedUrl("/profile/password?first")).andReturn().getRequest().getSession();
        mvc.perform(post("/profile/password").session(first).with(csrf()).param("currentPassword", "First12345")
                .param("newPassword", PASSWORD).param("confirmPassword", PASSWORD)).andExpect(redirectedUrl("/"));
    }

    private MockHttpSession login(String code, String username, String password) throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("school", code).param("username", username)
                .param("password", password)).andReturn();
        assertThat(r.getResponse().getRedirectedUrl()).doesNotContain("/login");
        return (MockHttpSession) r.getRequest().getSession();
    }

    private List<String> names(String table, String code) {
        return jdbc.queryForList("select distinct t.name from " + table + " t join schools s on s.id = t.school_id "
                + "where s.code = ?", String.class, code);
    }

    @Test
    void eachTypeStartsWithItsOwnCourses() {
        assertThat(names("classes", "COL-1")).hasSize(12).contains("B.Com 1st Year", "BCA 3rd Year").doesNotContain("Class 1");
        assertThat(names("sections", "COL-1")).containsExactly("A");
        assertThat(names("classes", "COACH-1")).contains("JEE", "NEET").doesNotContain("Class 1", "B.Com 1st Year");
        assertThat(names("sections", "COACH-1")).containsExactlyInAnyOrder("Morning", "Evening");
        assertThat(jdbc.queryForObject("select institution_type from schools where code = 'SSPS'", String.class)).isEqualTo("SCHOOL");
    }

    @Test
    void everyTypeHasItsOwn3dPictures() throws Exception {
        for (var type : com.school.entity.enums.InstitutionType.values()) {
            for (String kind : List.of("login", "banner")) {
                mvc.perform(get("/images/" + type.name().toLowerCase() + "-3d-" + kind + ".webp")).andExpect(status().isOk());
            }
        }
    }

    @Test
    void pagesGetTheWordsOfTheType() throws Exception {
        mvc.perform(get("/dashboard").session(login("COL-1", "admin", PASSWORD))).andExpect(status().isOk())
                .andExpect(model().attribute("terms", com.school.entity.enums.InstitutionType.COLLEGE));
        mvc.perform(get("/academics/classes").session(login("COACH-1", "admin", PASSWORD))).andExpect(status().isOk())
                .andExpect(model().attribute("terms", com.school.entity.enums.InstitutionType.COACHING));
        mvc.perform(get("/dashboard").session(login("SSPS", "admin", "Admin@12345"))).andExpect(status().isOk())
                .andExpect(model().attribute("terms", com.school.entity.enums.InstitutionType.SCHOOL));
    }

    @Test
    void aCoachingCentreAdmitsStudentsAndMayAddMoreThanTwelveCourses() throws Exception {
        MockHttpSession admin = login("COACH-1", "admin", PASSWORD);
        Long batch = jdbc.queryForObject("select min(t.id) from sections t join schools s on s.id = t.school_id where s.code = 'COACH-1'", Long.class);
        mvc.perform(post("/users/register/student").session(admin).with(csrf()).param("firstName", "Coached").param("gender", "MALE")
                .param("dateOfBirth", "2008-05-05").param("sectionId", batch.toString())
                .param("admissionDate", java.time.LocalDate.now().toString()).param("fatherName", "F").param("parentPhone", "9123400077"))
                .andExpect(status().is3xxRedirection());
        assertThat(jdbc.queryForObject("select count(*) from students t join schools s on s.id = t.school_id "
                + "where s.code = 'COACH-1' and t.first_name = 'Coached'", Long.class)).isEqualTo(1);
        mvc.perform(post("/api/academics/classes").session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"GATE\",\"numericLevel\":20}")).andExpect(status().is2xxSuccessful());
    }

    @Test
    void ownerSeesAllTypesTogetherAndTheTypeIsChecked() throws Exception {
        MockHttpSession administrator = login("PLATFORM", "superadmin", "Owner@12345");
        mvc.perform(get("/admin/schools").session(administrator)).andExpect(status().isOk()).andExpect(model().attributeExists("totals"));
        mvc.perform(get("/api/admin/schools").session(administrator)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='COL-1')].type").value("COLLEGE"))
                .andExpect(jsonPath("$[?(@.code=='COACH-1')].type").value("COACHING"));
        mvc.perform(post("/admin/schools").session(administrator).with(csrf()).param("type", "HOSPITAL").param("name", "X").param("code", "XXX-1")
                .param("state", "Bihar").param("adminName", "H").param("adminUsername", "admin"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("schoolForm", "type"));
        assertThat(schools.byCode("XXX-1")).isEmpty();
    }

    @Test
    void administratorMayChangeTheTypeAndLeavingItOutKeepsIt() throws Exception {
        MockHttpSession admin = login("COL-1", "admin", PASSWORD);
        try {
            change(admin, "{\"name\":\"City College\",\"type\":\"COACHING\"}", "COACHING");
            change(admin, "{\"name\":\"City College\"}", "COACHING");
        } finally {
            change(admin, "{\"name\":\"City College\",\"type\":\"COLLEGE\"}", "COLLEGE");
        }
        assertThat(jdbc.queryForObject("select institution_type from schools where code = 'COACH-1'", String.class)).isEqualTo("COACHING");
    }

    private void change(MockHttpSession admin, String body, String expected) throws Exception {
        mvc.perform(put("/api/settings/school").session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value(expected));
    }
}
