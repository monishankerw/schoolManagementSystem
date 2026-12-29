package com.school.api;

import com.school.security.SecurityUser;
import com.school.service.MediaService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/**
 * Serves uploaded images at /media/{key}/{name}. Branding images are public (the login page needs them); photos
 * of people are shown only to those who may see them. Every upload gets a new random key, so responses are cached for a year.
 */
@RestController
public class MediaServeController {

    private final MediaService mediaService;

    public MediaServeController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @GetMapping("/media/{key}/{name:.+}")
    public ResponseEntity<byte[]> serve(@PathVariable String key, @PathVariable String name,
                                        @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        if (!key.matches("[0-9a-f-]{36}")) {
            return ResponseEntity.notFound().build();
        }
        MediaService.StoredImage image = mediaService.load(key);
        if (!image.slot().isBranding() && !mediaService.canViewPhoto(viewer(), key, image.slot())) {
            return ResponseEntity.notFound().build();   // do not reveal that the photo exists
        }
        String etag = "\"" + image.sha256() + "\"";
        CacheControl cache = image.slot().isBranding()
                ? CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable()
                : CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate();
        if (etag.equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .eTag(etag)
                .cacheControl(cache)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(image.bytes());
    }

    private static SecurityUser viewer() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof SecurityUser user ? user : null;
    }
}
