package com.school.subscription;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.config.AppProperties;
import com.school.entity.enums.SubscriptionPlan;
import com.school.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * License keys: {@code SSL1.<base64url payload>.<base64url Ed25519 signature>}. The payload names the school code,
 * plan and expiry date. Only the vendor holds the private key; installations verify with the public key, so a school
 * cannot create keys for itself even though it runs the server.
 */
@Service
public class LicenseKeyService {

    private static final String PREFIX = "SSL1";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final AppProperties.SubscriptionConfig config;
    private final ObjectMapper json = new ObjectMapper();

    public LicenseKeyService(AppProperties properties) {
        this.config = properties.getSubscription();
    }

    /** Decoded, verified content of a license key. */
    public record License(String licenseId, String schoolCode, SubscriptionPlan plan, LocalDate expiresOn, LocalDate issuedOn) {
    }

    public boolean canVerify() {
        return StringUtils.hasText(config.getLicensePublicKey());
    }

    public boolean canIssue() {
        return StringUtils.hasText(config.getLicensePrivateKey());
    }

    /** Vendor side: signs a new key. */
    public String issue(String schoolCode, SubscriptionPlan plan, LocalDate expiresOn) {
        if (!canIssue()) {
            throw new BusinessException("License issuing is not configured on this server.");
        }
        if (plan == null || plan == SubscriptionPlan.TRIAL) {
            throw new BusinessException("Choose a paid plan (MONTHLY or YEARLY).");
        }
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("lid", UUID.randomUUID().toString());
        payload.put("school", schoolCode.trim().toUpperCase());
        payload.put("plan", plan.name());
        payload.put("exp", expiresOn.toString());
        payload.put("iat", LocalDate.now().toString());
        try {
            String body = B64.encodeToString(json.writeValueAsBytes(payload));
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(privateKey());
            signer.update(body.getBytes(StandardCharsets.US_ASCII));
            return PREFIX + "." + body + "." + B64.encodeToString(signer.sign());
        } catch (Exception e) {
            throw new IllegalStateException("Could not sign the license key", e);
        }
    }

    /** School side: checks the signature and decodes the key. Expiry and school are checked by the caller. */
    public License verify(String key) {
        if (!canVerify()) {
            throw new BusinessException("License activation is not configured on this server "
                    + "(SUBSCRIPTION_LICENSE_PUBLIC_KEY is missing). Contact your vendor.");
        }
        String k = key == null ? "" : key.replaceAll("\\s", "");
        String[] parts = k.split("\\.");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            throw new BusinessException("This is not a valid license key.");
        }
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey());
            verifier.update(parts[1].getBytes(StandardCharsets.US_ASCII));
            if (!verifier.verify(B64D.decode(parts[2]))) {
                throw new BusinessException("This license key is not genuine.");
            }
            @SuppressWarnings("unchecked")
            Map<String, String> p = json.readValue(B64D.decode(parts[1]), Map.class);
            return new License(p.get("lid"), p.get("school"), SubscriptionPlan.valueOf(p.get("plan")),
                    LocalDate.parse(p.get("exp")), LocalDate.parse(p.get("iat")));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("This license key is not genuine.");
        }
    }

    private PublicKey publicKey() throws GeneralSecurityException {
        return KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(config.getLicensePublicKey().trim())));
    }

    private PrivateKey privateKey() throws GeneralSecurityException {
        return KeyFactory.getInstance("Ed25519")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(config.getLicensePrivateKey().trim())));
    }
}
