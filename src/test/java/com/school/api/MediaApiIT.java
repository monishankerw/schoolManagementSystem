package com.school.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.entity.Student;
import com.school.repository.MediaFileRepository;
import com.school.repository.StudentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Branding/media API: uploads, validation, rotation, serving rules and student photos. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MediaApiIT {

    @Autowired MockMvc mvc;
    @Autowired com.school.security.CustomUserDetailsService accounts;
    @Autowired StudentRepository studentRepository;
    @Autowired MediaFileRepository mediaRepository;
    private final ObjectMapper json = new ObjectMapper();

    private static byte[] png(int w, int h) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    private JsonNode upload(String slot, byte[] bytes, String name) throws Exception {
        String body = mvc.perform(multipart("/api/media").file(new MockMultipartFile("file", name, "image/png", bytes))
                        .param("slot", slot).with(user("admin").roles("OWNER")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private JsonNode branding() throws Exception {
        return json.readTree(mvc.perform(get("/api/branding")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void brandingIsPublicAndDefaultsToBundledCampusPhoto() throws Exception {
        mvc.perform(get("/api/branding").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginBackgrounds[0]").value("/images/campus-photo.webp"))
                .andExpect(jsonPath("$.dashboardBackgrounds[0]").value("/images/campus-photo.webp"))
                .andExpect(jsonPath("$.logoUrl").value("/images/logo.svg"))
                .andExpect(jsonPath("$.rotationSeconds").value(8));
    }

    @Test
    void uploadedBackgroundsRotateAndAreServedSafely() throws Exception {
        JsonNode first = upload("LOGIN_BACKGROUND", png(1600, 900), "front.png");
        JsonNode second = upload("LOGIN_BACKGROUND", png(1600, 900), "garden.png");
        assertThat(first.get("width").asInt()).isEqualTo(1600);

        JsonNode b = branding();
        assertThat(b.get("loginBackgrounds")).hasSize(2);
        assertThat(b.get("loginBackgrounds").get(0).asText()).isEqualTo(first.get("url").asText());
        assertThat(b.get("dashboardBackgrounds").get(0).asText()).isEqualTo("/images/campus-photo.webp");

        mvc.perform(get(second.get("url").asText()).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("sandbox")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("immutable")));
    }

    @Test
    void builtIn3dPicturesAreAcceptedByTheImageApi() throws Exception {
        for (String[] picture : new String[][]{{"LOGIN_BACKGROUND", "school-3d-login.webp", "loginBackgrounds"},
                {"DASHBOARD_BACKGROUND", "school-3d-banner.webp", "dashboardBackgrounds"}}) {
            mvc.perform(get("/images/" + picture[1]).with(anonymous())).andExpect(status().isOk());
            byte[] bytes = new org.springframework.core.io.ClassPathResource("static/images/" + picture[1]).getContentAsByteArray();
            JsonNode saved = upload(picture[0], bytes, picture[1]);
            assertThat(saved.get("originalName").asText()).isEqualTo(picture[1]);   // branding.js finds it again by this name
            assertThat(saved.get("active").asBoolean()).isTrue();
            assertThat(branding().get(picture[2]).get(0).asText()).isEqualTo(saved.get("url").asText());
        }
        mvc.perform(get("/settings/branding").with(user("admin").roles("OWNER"))).andExpect(status().isOk());
    }

    @Test
    void singleSlotKeepsOnlyLatestActiveAndCanRevert() throws Exception {
        JsonNode oldLogo = upload("LOGO", png(200, 200), "old.png");
        JsonNode newLogo = upload("LOGO", png(200, 200), "new.png");
        assertThat(branding().get("logoUrl").asText()).isEqualTo(newLogo.get("url").asText());

        mvc.perform(patch("/api/media/" + oldLogo.get("id").asLong()).with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        assertThat(branding().get("logoUrl").asText()).isEqualTo(oldLogo.get("url").asText());

        mvc.perform(delete("/api/media/" + oldLogo.get("id").asLong()).with(user("admin").roles("OWNER")))
                .andExpect(status().isNoContent());
        mvc.perform(get(oldLogo.get("url").asText())).andExpect(status().isNotFound());
        assertThat(branding().get("logoUrl").asText()).isEqualTo("/images/logo.svg");   // newLogo was deactivated earlier
    }

    @Test
    void invalidUploadsAreRejected() throws Exception {
        byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>".getBytes();
        mvc.perform(multipart("/api/media").file(new MockMultipartFile("file", "logo.png", "image/png", svg))
                        .param("slot", "LOGO").with(user("admin").roles("OWNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Unsupported file")));
        mvc.perform(multipart("/api/media").file(new MockMultipartFile("file", "tiny.png", "image/png", png(300, 200)))
                        .param("slot", "DASHBOARD_BACKGROUND").with(user("admin").roles("OWNER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("too small")));
        mvc.perform(multipart("/api/media").file(new MockMultipartFile("file", "x.png", "image/png", png(400, 400)))
                        .param("slot", "STUDENT_PHOTO").with(user("admin").roles("OWNER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsManageImages() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "bg.png", "image/png", png(1200, 700));
        mvc.perform(multipart("/api/media").file(file).param("slot", "LOGO").with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/media").file(file).param("slot", "LOGO"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/media").with(user("p").roles("PARENT"))).andExpect(status().isForbidden());
    }

    @Test
    void rotationIntervalIsValidated() throws Exception {
        mvc.perform(put("/api/branding/rotation").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seconds\":15}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rotationSeconds").value(15));
        mvc.perform(put("/api/branding/rotation").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seconds\":1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/branding/rotation").with(user("admin").roles("OWNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"seconds\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rotationSeconds").value(0));
    }

    @Test
    void studentPhotoUploadReplacesOldOneAndIsPrivate() throws Exception {
        Student s = studentRepository.findAll().get(0);
        String body = mvc.perform(multipart("/api/students/" + s.getId() + "/photo")
                        .file(new MockMultipartFile("file", "p1.png", "image/png", png(300, 400)))
                        .with(user("principal").roles("PRINCIPAL")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String firstUrl = json.readTree(body).get("url").asText();
        assertThat(studentRepository.findById(s.getId()).orElseThrow().getPhotoUrl()).isEqualTo(firstUrl);

        mvc.perform(get(firstUrl).with(anonymous())).andExpect(status().isNotFound());
        mvc.perform(get(firstUrl).with(user(accounts.loadUserByUsername("teacher")))).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("private")));

        mvc.perform(multipart("/api/students/" + s.getId() + "/photo")
                        .file(new MockMultipartFile("file", "p2.png", "image/png", png(300, 400)))
                        .with(user("admin").roles("OWNER")))
                .andExpect(status().isCreated());
        mvc.perform(get(firstUrl).with(user(accounts.loadUserByUsername("teacher")))).andExpect(status().isNotFound());

        mvc.perform(multipart("/api/students/" + s.getId() + "/photo")
                        .file(new MockMultipartFile("file", "p3.png", "image/png", png(300, 400)))
                        .with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownOrMalformedMediaKeysGive404() throws Exception {
        mvc.perform(get("/media/00000000-0000-0000-0000-000000000000/x.png")).andExpect(status().isNotFound());
        mvc.perform(get("/media/not-a-key/x.png")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminBrandingPageUploadsThroughTheWeb() throws Exception {
        mvc.perform(get("/settings/branding")).andExpect(status().isOk()).andExpect(view().name("settings/branding"));
        mvc.perform(multipart("/settings/branding/upload")
                        .file(new MockMultipartFile("file", "hero.png", "image/png", png(1920, 1080)))
                        .param("slot", "DASHBOARD_BACKGROUND").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/settings/branding*"));
        assertThat(branding().get("dashboardBackgrounds").get(0).asText()).startsWith("/media/");
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teachersCannotOpenBrandingPage() throws Exception {
        mvc.perform(get("/settings/branding")).andExpect(status().isForbidden());
    }
}
