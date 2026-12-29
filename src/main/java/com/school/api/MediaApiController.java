package com.school.api;

import com.school.dto.BrandingView;
import com.school.dto.MediaFileResponse;
import com.school.entity.enums.ImageSlot;
import com.school.exception.BusinessException;
import com.school.service.BrandingService;
import com.school.service.MediaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Images and branding API.
 * <pre>
 * GET    /api/branding                 current images used by every page (public)
 * GET    /api/media/slots              all replaceable image slots and their defaults   (OWNER)
 * GET    /api/media?slot=              uploaded branding images                          (OWNER)
 * POST   /api/media                    multipart: file, slot, altText -> upload         (OWNER)
 * PATCH  /api/media/{id}               {"active", "sortOrder", "altText"}               (OWNER)
 * DELETE /api/media/{id}                                                                (OWNER)
 * PUT    /api/branding/rotation        {"seconds": 8}  automatic background change      (OWNER)
 * POST   /api/students/{id}/photo      multipart: file                                  (OWNER, PRINCIPAL)
 * DELETE /api/students/{id}/photo                                                       (OWNER, PRINCIPAL)
 * </pre>
 */
@RestController
@RequestMapping("/api")
public class MediaApiController {

    private final MediaService mediaService;
    private final BrandingService brandingService;

    public MediaApiController(MediaService mediaService, BrandingService brandingService) {
        this.mediaService = mediaService;
        this.brandingService = brandingService;
    }

    @GetMapping("/branding")
    public BrandingView branding() {
        return brandingService.current();
    }

    public record ThemePreview(String css) {
    }

    /** The CSS these colours would give, for the preview on the branding page. Saves nothing. */
    @GetMapping("/branding/preview")
    @PreAuthorize("hasRole('OWNER')")
    public ThemePreview preview(@jakarta.validation.Valid com.school.dto.ThemeForm form) {
        return new ThemePreview(com.school.utility.ThemeCss.of(form.getPrimaryColor(), form.getSecondaryColor(),
                form.getBackgroundColor(), form.getSidebarColor(), form.getHeaderColor(), form.getButtonColor()));
    }

    @GetMapping("/branding/theme")
    @PreAuthorize("hasRole('OWNER')")
    public com.school.dto.ThemeForm theme() {
        return brandingService.theme();
    }

    @org.springframework.web.bind.annotation.PutMapping("/branding/theme")
    @PreAuthorize("hasRole('OWNER')")
    public BrandingView saveTheme(@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody com.school.dto.ThemeForm form) {
        return brandingService.updateTheme(form);
    }

    @GetMapping("/media/slots")
    @PreAuthorize("hasRole('OWNER')")
    public List<Map<String, Object>> slots() {
        return Arrays.stream(ImageSlot.values()).map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("slot", s.name());
            m.put("description", s.getDescription());
            m.put("multiple", s.isMultiple());
            m.put("public", s.isBranding());
            m.put("defaultUrl", s.getDefaultPath());
            return m;
        }).toList();
    }

    @GetMapping("/media")
    @PreAuthorize("hasRole('OWNER')")
    public List<MediaFileResponse> list(@RequestParam(required = false) ImageSlot slot) {
        return mediaService.brandingImages(slot).stream().map(MediaFileResponse::of).toList();
    }

    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public MediaFileResponse upload(@RequestParam ImageSlot slot, @RequestPart("file") MultipartFile file,
                                    @RequestParam(required = false) String altText) {
        return MediaFileResponse.of(mediaService.upload(slot, bytes(file), file.getOriginalFilename(), altText));
    }

    @PatchMapping("/media/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public MediaFileResponse update(@PathVariable Long id, @RequestBody MediaUpdateRequest request) {
        return MediaFileResponse.of(mediaService.update(id, request.active(), request.sortOrder(), request.altText()));
    }

    @DeleteMapping("/media/{id}")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        mediaService.delete(id);
    }

    @PutMapping("/branding/rotation")
    @PreAuthorize("hasRole('OWNER')")
    public BrandingView rotation(@RequestBody RotationRequest request) {
        if (request.seconds() == null) {
            throw new BusinessException("seconds is required");
        }
        return brandingService.updateRotationSeconds(request.seconds());
    }

    @PostMapping(value = "/students/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public MediaFileResponse studentPhoto(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return MediaFileResponse.of(mediaService.uploadStudentPhoto(id, bytes(file), file.getOriginalFilename()));
    }

    @DeleteMapping("/students/{id}/photo")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStudentPhoto(@PathVariable Long id) {
        mediaService.removeStudentPhoto(id);
    }

    public record MediaUpdateRequest(Boolean active, Integer sortOrder, String altText) {
    }

    public record RotationRequest(Integer seconds) {
    }

    static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("The upload could not be read. Please try again.");
        }
    }
}
