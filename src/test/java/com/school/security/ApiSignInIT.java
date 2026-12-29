package com.school.security;

import com.school.tenancy.SchoolDirectory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The sign-in page signs in through the API and gets a browser session. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiSignInIT {

    @Autowired MockMvc mvc;
    @Autowired SchoolDirectory schools;

    private ResultActions signIn(MockHttpSession session, String school, String body) throws Exception {
        return mvc.perform(post("/api/auth/session").with(csrf().asHeader()).session(session)
                .header("X-School-Code", school).contentType("application/json").content(body));
    }

    private static String body(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private String school() {
        return schools.firstSchool().orElseThrow().code();
    }

    @Test
    void opensASessionAndTellsWhichPageToOpen() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();
        signIn(session, school(), body(" teacher ", "Demo@12345")).andExpect(status().isOk())
                .andExpect(jsonPath("$.redirect").value("/dashboard"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        assertThat(session.getId()).isNotEqualTo(before);   // no session fixation
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());

        MockHttpSession parent = new MockHttpSession();
        signIn(parent, school(), body("parent", "Demo@12345")).andExpect(jsonPath("$.redirect").value("/portal"));
    }

    @Test
    void returnsToThePageThatAskedForTheSignIn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/students").session(session)).andExpect(status().is3xxRedirection());
        signIn(session, school(), body("teacher", "Demo@12345")).andExpect(status().isOk())
                .andExpect(jsonPath("$.redirect").value(containsString("/students")));
    }

    @Test
    void refusalsAreJsonAndSayNothingAboutTheReason() throws Exception {
        String[] answers = {
            signIn(new MockHttpSession(), school(), body("teacher", "wrong")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString(),
            signIn(new MockHttpSession(), school(), body("nobody", "wrong")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString(),
            signIn(new MockHttpSession(), "NOSUCHSCHOOL", body("nobody", "wrong")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString()};
        assertThat(answers[1]).isEqualTo(answers[0]);
        assertThat(answers[2]).isEqualTo(answers[0]);
        MockHttpSession session = new MockHttpSession();
        signIn(session, school(), body("teacher", "wrong"));
        mvc.perform(get("/dashboard").session(session)).andExpect(status().is3xxRedirection());
    }

    @Test
    void badInputIsRefused() throws Exception {
        for (String bad : new String[]{"", "not json", "[]", "{}", body("", ""), body("teacher", ""),
                "{\"username\":{\"a\":1},\"password\":true}", body("teacher", "x".repeat(5000))}) {
            signIn(new MockHttpSession(), school(), bad).andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/json"));
        }
    }

    /** Otherwise another website could sign a visitor in to an account of its own. */
    @Test
    void needsTheTokenOfThePage() throws Exception {
        mvc.perform(post("/api/auth/session").header("X-School-Code", school()).contentType("application/json")
                        .content(body("teacher", "Demo@12345")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PAGE_EXPIRED"));
    }

    @Test
    void theOtherWaysStillWork() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "teacher").param("password", "wrong"))
                .andExpect(r -> assertThat(r.getResponse().getRedirectedUrl()).isEqualTo("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", "teacher").param("password", "Demo@12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(r -> assertThat(r.getResponse().getRedirectedUrl()).endsWith("/dashboard"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(body("teacher", "Demo@12345")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").exists());
        mvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());
    }
}
