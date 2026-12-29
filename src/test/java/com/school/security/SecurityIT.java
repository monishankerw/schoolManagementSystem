package com.school.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIT {

    @Autowired MockMvc mvc;

    @Test
    void anonymousIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/students")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void loginPageAndHealthArePublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void bootstrapAdminCanLogIn() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("Admin@12345"))
                .andExpect(authenticated().withRoles("OWNER"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void wrongPasswordFails() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("nope"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void portalUserIsSentToPortal() throws Exception {
        mvc.perform(formLogin("/login").user("parent").password("Demo@12345"))
                .andExpect(authenticated().withRoles("PARENT"))
                .andExpect(redirectedUrl("/portal"));
    }

    @Test
    @WithMockUser(roles = "PARENT")
    void parentCannotOpenStaffPages() throws Exception {
        mvc.perform(get("/dashboard")).andExpect(status().isForbidden());
        mvc.perform(get("/students")).andExpect(status().isForbidden());
        mvc.perform(get("/fees")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotOpenAdminPages() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isForbidden());
        mvc.perform(get("/settings")).andExpect(status().isForbidden());
        mvc.perform(get("/audit")).andExpect(status().isForbidden());
        mvc.perform(get("/salary")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void postWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/users").param("username", "x").param("fullName", "X"))
                .andExpect(status().isForbidden());
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"))
                .andExpect(header().exists("Content-Security-Policy"));
    }

    @Test
    void getLogoutIsHarmlessAndNotRememberedAsLoginTarget() throws Exception {
        mvc.perform(get("/logout")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void accessDeniedPageAnswers403ForAnyMethod() throws Exception {
        mvc.perform(post("/access-denied").with(csrf()).with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/access-denied").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
    }

    @Test
    void logoutRequiresPost() throws Exception {
        mvc.perform(post("/logout").with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }
}
