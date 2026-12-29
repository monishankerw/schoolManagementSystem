package com.school.subscription;

import com.school.config.AppProperties;
import com.school.entity.enums.SubscriptionPlan;
import com.school.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.LocalDate;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseKeyServiceTest {

    static KeyPair keyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    static LicenseKeyService service(KeyPair signing, KeyPair verifying) {
        AppProperties props = new AppProperties();
        if (signing != null) {
            props.getSubscription().setLicensePrivateKey(Base64.getEncoder().encodeToString(signing.getPrivate().getEncoded()));
        }
        if (verifying != null) {
            props.getSubscription().setLicensePublicKey(Base64.getEncoder().encodeToString(verifying.getPublic().getEncoded()));
        }
        return new LicenseKeyService(props);
    }

    @Test
    void issuedKeyVerifiesAndCarriesItsTerms() throws Exception {
        KeyPair kp = keyPair();
        LicenseKeyService s = service(kp, kp);
        String key = s.issue("ssps", SubscriptionPlan.YEARLY, LocalDate.of(2027, 12, 31));
        assertThat(key).startsWith("SSL1.");
        LicenseKeyService.License l = s.verify("  " + key.substring(0, 20) + "\n" + key.substring(20) + " ");
        assertThat(l.schoolCode()).isEqualTo("SSPS");
        assertThat(l.plan()).isEqualTo(SubscriptionPlan.YEARLY);
        assertThat(l.expiresOn()).isEqualTo(LocalDate.of(2027, 12, 31));
        assertThat(l.licenseId()).hasSize(36);
    }

    @Test
    void tamperedOrForeignKeysAreRejected() throws Exception {
        KeyPair vendor = keyPair();
        String key = service(vendor, vendor).issue("SSPS", SubscriptionPlan.MONTHLY, LocalDate.now().plusMonths(1));
        String[] parts = key.split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(parts[1])).replace("MONTHLY", "YEARLY").getBytes());
        assertThatThrownBy(() -> service(null, vendor).verify(parts[0] + "." + forgedPayload + "." + parts[2]))
                .isInstanceOf(BusinessException.class).hasMessageContaining("not genuine");

        String selfMade = service(keyPair(), null).issue("SSPS", SubscriptionPlan.YEARLY, LocalDate.now().plusYears(5));
        assertThatThrownBy(() -> service(null, vendor).verify(selfMade)).hasMessageContaining("not genuine");
        assertThatThrownBy(() -> service(null, vendor).verify("hello")).hasMessageContaining("not a valid license key");
    }

    @Test
    void activationNeedsThePublicKeyAndIssuingNeedsThePrivateKey() throws Exception {
        assertThatThrownBy(() -> service(null, null).verify("SSL1.a.b")).hasMessageContaining("not configured");
        assertThatThrownBy(() -> service(null, keyPair()).issue("SSPS", SubscriptionPlan.YEARLY, LocalDate.now().plusDays(1)))
                .hasMessageContaining("not configured");
        KeyPair kp = keyPair();
        assertThatThrownBy(() -> service(kp, kp).issue("SSPS", SubscriptionPlan.TRIAL, LocalDate.now().plusDays(1)))
                .hasMessageContaining("paid plan");
    }
}
