package com.school.controller;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GuideControllerIT {

    @Autowired MockMvc mvc;

    private String text(String url, RequestPostProcessor as) throws Exception {
        byte[] pdf = mvc.perform(get(url).with(as)).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf")).andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(pdf);
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= reader.getNumberOfPages(); i++) {
            sb.append(new PdfTextExtractor(reader).getTextFromPage(i)).append('\n');
        }
        return sb.toString();
    }

    @Test
    void eachRoleGetsItsOwnSteps() throws Exception {
        assertThat(text("/guide/how-it-works.pdf", user("t").roles("TEACHER")))
                .contains("mark attendance").contains("at a glance").doesNotContain("Audit logs", "salary structure");
        assertThat(text("/guide/how-it-works.pdf", user("p").roles("PARENT")))
                .contains("report card").doesNotContain("at a glance", "Audit logs");
        assertThat(text("/guide/how-it-works.pdf", user("a").roles("OWNER")))
                .contains("Audit logs", "Librarian", "Accountant", "Parent");
    }

    @Test
    void onlyTheSignInGuideIsPublic() throws Exception {
        assertThat(text("/guide/getting-started.pdf", anonymous())).contains("Signing in").doesNotContain("Audit logs");
        mvc.perform(get("/guide/how-it-works.pdf").with(anonymous())).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aboutPdfIsPublicAndCoversSchoolsAndPeople() throws Exception {
        assertThat(text("/guide/about.pdf", anonymous()))
                .contains("Who it is for", "Colleges", "Coaching centres", "Who uses it", "Accountant", "How to get started");
    }

    /** Every link in the guide must be a page the role can really open. */
    @Test
    void everyLinkedPageOpensForItsRole() throws Exception {
        for (var e : com.school.service.GuideLinks.byRole().entrySet()) {
            String login = switch (e.getKey()) {
                case OWNER -> "admin";
                default -> e.getKey().name().toLowerCase().replace("_", "");
            };
            Long school = e.getKey() == com.school.entity.enums.RoleName.SUPER_ADMIN ? schools.platform().id()
                    : schools.firstSchool().orElseThrow().id();
            var principal = com.school.tenancy.SchoolScope.call(school, () -> userDetailsService.loadUserByUsername(login));
            for (String path : e.getValue()) {
                int status = mvc.perform(get(path).with(user(principal))).andReturn().getResponse().getStatus();
                assertThat(status).as(e.getKey() + " " + path).isEqualTo(200);
            }
        }
    }

    @Autowired com.school.security.CustomUserDetailsService userDetailsService;
    @Autowired com.school.tenancy.SchoolDirectory schools;
}
