package com.school.controller;

import com.school.entity.enums.RoleName;
import com.school.service.GuidePdfService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Arrays;
import java.util.List;

/** Help PDFs: a public getting-started guide, and a how-it-works guide for the signed-in user's roles. */
@Controller
public class GuideController {

    private final GuidePdfService guidePdfService;

    public GuideController(GuidePdfService guidePdfService) {
        this.guidePdfService = guidePdfService;
    }

    @GetMapping("/guide/getting-started.pdf")
    public ResponseEntity<byte[]> gettingStarted() {
        return FeeController.pdf(guidePdfService.gettingStarted(baseUrl()), "getting-started.pdf");
    }

    @GetMapping("/guide/about.pdf")
    public ResponseEntity<byte[]> about() {
        return FeeController.pdf(guidePdfService.about(), "about-smartschool.pdf");
    }

    @GetMapping("/guide/how-it-works.pdf")
    public ResponseEntity<byte[]> howItWorks(Authentication authentication) {
        List<RoleName> roles = Arrays.stream(RoleName.values())
                .filter(r -> authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(r.authority())))
                .toList();
        return FeeController.pdf(guidePdfService.forRoles(roles, baseUrl()), "how-it-works.pdf");
    }

    private static String baseUrl() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
    }
}
