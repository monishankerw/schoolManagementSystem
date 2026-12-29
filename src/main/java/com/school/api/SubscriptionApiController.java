package com.school.api;

import com.school.entity.enums.SubscriptionPlan;
import com.school.exception.ResourceNotFoundException;
import com.school.config.AppProperties;
import com.school.subscription.LicenseKeyService;
import com.school.subscription.SubscriptionService;
import com.school.subscription.SubscriptionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Map;

/**
 * <pre>
 * GET  /api/subscription            status (OWNER)
 * POST /api/subscription/activate   {"licenseKey"} (OWNER)
 * POST /api/vendor/licenses         {"schoolCode","plan","months"|"expiresOn"} with header X-Vendor-Token
 *                                   (only on the vendor's instance: needs the private key and the token)
 * </pre>
 */
@RestController
public class SubscriptionApiController {

    private final SubscriptionService subscriptionService;
    private final LicenseKeyService licenseKeys;
    private final AppProperties.SubscriptionConfig config;

    public SubscriptionApiController(SubscriptionService subscriptionService, LicenseKeyService licenseKeys,
                                     AppProperties properties) {
        this.subscriptionService = subscriptionService;
        this.licenseKeys = licenseKeys;
        this.config = properties.getSubscription();
    }

    @GetMapping("/api/subscription")
    @PreAuthorize("hasRole('OWNER')")
    public SubscriptionStatus status() {
        return subscriptionService.currentStatus();
    }

    @PostMapping("/api/subscription/activate")
    @PreAuthorize("hasRole('OWNER')")
    public SubscriptionStatus activate(@Valid @RequestBody ActivateRequest request) {
        return subscriptionService.activate(request.licenseKey());
    }

    @PostMapping("/api/vendor/licenses")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> issue(@RequestHeader(value = "X-Vendor-Token", required = false) String token,
                                     @Valid @RequestBody IssueRequest request) {
        // Invisible (404) unless this server is configured as the vendor's key-issuing instance.
        if (!StringUtils.hasText(config.getVendorToken()) || !licenseKeys.canIssue() || token == null
                || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                config.getVendorToken().getBytes(StandardCharsets.UTF_8))) {
            throw new ResourceNotFoundException("Not found");
        }
        String key = subscriptionService.issueLicense(request.schoolCode(), request.plan(), request.months(), request.expiresOn());
        return Map.of("licenseKey", key);
    }

    public record ActivateRequest(@NotBlank @Size(max = 2000) String licenseKey) {
    }

    public record IssueRequest(@NotBlank @Size(max = 30) String schoolCode, @NotNull SubscriptionPlan plan,
                               Integer months, LocalDate expiresOn) {
    }
}
