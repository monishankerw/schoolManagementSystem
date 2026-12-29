package com.school.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.repository.SchoolClassRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Classes/sections/subjects API: CRUD, validation errors, business rules, roles, and CSRF for browser calls. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AcademicApiIT {

    @Autowired MockMvc mvc;
    @Autowired SchoolClassRepository classRepository;
    private final ObjectMapper json = new ObjectMapper();

    /** A browser request: the session cookie is present, so a CSRF token is required for writes. */
    private static final Cookie SESSION = new Cookie("JSESSIONID", "browser-session");

    private String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    private Long classId(String name) {
        return classRepository.findAll().stream().filter(c -> c.getName().equals(name)).findFirst().orElseThrow().getId();
    }

    @Test
    void classCrudThroughApi() throws Exception {
        String created = mvc.perform(post("/api/academics/classes").with(user("a").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "Pre-KG", "numericLevel", 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Pre-KG"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        mvc.perform(put("/api/academics/classes/" + id).with(user("a").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("name", "Pre-KG", "numericLevel", 0, "description", "Playgroup"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("Playgroup"));
        mvc.perform(get("/api/academics/classes/" + id).with(user("t").roles("TEACHER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("Playgroup"));
        mvc.perform(delete("/api/academics/classes/" + id).with(user("a").roles("OWNER"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/academics/classes/" + id).with(user("a").roles("OWNER"))).andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsComeBackPerField() throws Exception {
        mvc.perform(post("/api/academics/classes").with(user("a").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "", "numericLevel", 100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.numericLevel").exists());
    }

    @Test
    void businessRulesReturnReadableMessages() throws Exception {
        mvc.perform(post("/api/academics/classes").with(user("a").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "class 8", "numericLevel", 8))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("already exists")));
        mvc.perform(delete("/api/academics/classes/" + classId("Class 8")).with(user("a").roles("OWNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("sections")));
        Long section8A = json.readTree(mvc.perform(get("/api/academics/sections?classId=" + classId("Class 8"))
                .with(user("a").roles("OWNER"))).andReturn().getResponse().getContentAsString()).get(0).get("id").asLong();
        mvc.perform(delete("/api/academics/sections/" + section8A).with(user("a").roles("OWNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("has students")));
    }

    @Test
    void sectionAndSubjectLifecycle() throws Exception {
        Long class9 = classId("Class 9");
        JsonNode teachers = json.readTree(mvc.perform(get("/api/academics/teachers").with(user("a").roles("OWNER")))
                .andReturn().getResponse().getContentAsString());
        String section = mvc.perform(post("/api/academics/sections").with(user("p").roles("PRINCIPAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("classId", class9, "name", "b", "capacity", 35,
                                "classTeacherId", teachers.get(0).get("id").asLong()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayName").value("Class 9 - B"))
                .andExpect(jsonPath("$.classTeacherName").value(teachers.get(0).get("name").asText()))
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(section).get("capacity").asInt()).isEqualTo(35);

        mvc.perform(post("/api/academics/subjects").with(user("a").roles("OWNER")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("classId", class9, "name", "Physics", "code", "phy", "maxMarks", 80, "passMarks", 90))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Pass marks")));
        mvc.perform(post("/api/academics/subjects").with(user("a").roles("OWNER")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("classId", class9, "name", "Physics", "code", "phy", "maxMarks", 80, "passMarks", 27))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("PHY"))
                .andExpect(jsonPath("$.className").value("Class 9"));
        mvc.perform(get("/api/academics/subjects?classId=" + class9).with(user("t").roles("TEACHER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Physics"));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        mvc.perform(get("/api/academics/classes").with(user("t").roles("TEACHER"))).andExpect(status().isOk());
        mvc.perform(post("/api/academics/classes").with(user("t").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "X", "numericLevel", 1))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/academics/classes").with(user("p").roles("PARENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/academics/classes")).andExpect(status().isUnauthorized());
    }

    @Test
    void browserCallsWithSessionCookieNeedCsrfToken() throws Exception {
        mvc.perform(post("/api/academics/classes").with(user("a").roles("OWNER")).cookie(SESSION)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "Csrf Class", "numericLevel", 3))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/academics/classes").with(user("a").roles("OWNER")).with(csrf().asHeader()).cookie(SESSION)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "Csrf Class", "numericLevel", 3))))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/academics/classes").with(user("a").roles("OWNER")).cookie(SESSION))
                .andExpect(status().isOk());   // reads need no token
    }

    @Test
    void jwtClientsNeedNoCsrfEvenWithACookie() throws Exception {
        String token = json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("username", "admin", "password", "Admin@12345")))).andReturn().getResponse()
                .getContentAsString()).get("accessToken").asText();
        mvc.perform(post("/api/academics/classes").header("Authorization", "Bearer " + token).cookie(SESSION)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("name", "Jwt Class", "numericLevel", 4))))
                .andExpect(status().isCreated());
    }

    @Test
    void pagesRenderForReadersAndEditors() throws Exception {
        mvc.perform(get("/academics/classes").with(user("t").roles("TEACHER"))).andExpect(status().isOk())
                .andExpect(view().name("academics/classes"));
        mvc.perform(get("/academics/subjects").with(user("a").roles("OWNER"))).andExpect(status().isOk())
                .andExpect(view().name("academics/subjects"));
    }
}
