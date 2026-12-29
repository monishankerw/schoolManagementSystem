package com.school.subscription;

import com.school.config.AppProperties;
import com.school.entity.School;
import com.school.entity.Subscription;
import com.school.entity.SubscriptionLicense;
import com.school.entity.enums.SubscriptionPlan;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.SubscriptionLicenseRepository;
import com.school.repository.SubscriptionRepository;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import com.school.service.AuditService;
import com.school.service.SchoolContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Free trial of N logins (default 10) per school, then a paid plan activated with a vendor-signed license key.
 * <ul>
 *   <li>Every successful login (web or API, any role) uses one trial login. The count is taken atomically.</li>
 *   <li>When none is left (or a paid plan expired) new logins are refused; owners may still sign in, but
 *   only reach the Subscription page. Sessions opened earlier keep working until they end.</li>
 *   <li>A paid plan allows unlimited logins until its expiry date.</li>
 * </ul>
 */
@Service
public class SubscriptionService {

    /** Outcome of a successful password check. */
    public enum LoginDecision { ALLOWED, ADMIN_RESTRICTED, DENIED }

    private static final Logger log = LoggerFactory.getLogger(SubscriptionService.class);

    private final SubscriptionRepository repository;
    private final SubscriptionLicenseRepository licenseRepository;
    private final LicenseKeyService licenseKeys;
    private final SchoolContext schoolContext;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final AppProperties.SubscriptionConfig config;

    public SubscriptionService(SubscriptionRepository repository, SubscriptionLicenseRepository licenseRepository,
                               LicenseKeyService licenseKeys, SchoolContext schoolContext,
                               CurrentUserService currentUserService, AuditService auditService, AppProperties properties) {
        this.repository = repository;
        this.licenseRepository = licenseRepository;
        this.licenseKeys = licenseKeys;
        this.schoolContext = schoolContext;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.config = properties.getSubscription();
    }

    @Transactional
    public SubscriptionStatus currentStatus() {
        return new SubscriptionStatus(ensure(schoolContext.currentSchoolId()), config.isEnforce(), licenseKeys.canVerify());
    }

    @Transactional(readOnly = true)
    public List<SubscriptionLicense> licenses() {
        return licenseRepository.findBySchoolId(schoolContext.currentSchoolId());
    }

    /** Called once per successful login (after the password check). */
    @Transactional
    public LoginDecision recordLogin(SecurityUser user) {
        if (user.hasRole("SUPER_ADMIN")) {
            return LoginDecision.ALLOWED;   // not part of any school
        }
        Long schoolId = schoolContext.currentSchoolId();
        Subscription s = ensure(schoolId);
        SubscriptionStatus status = new SubscriptionStatus(s, config.isEnforce(), licenseKeys.canVerify());
        if (status.isPaidActive()) {
            repository.countLogin(schoolId);
            return LoginDecision.ALLOWED;
        }
        if (s.getPlan() == SubscriptionPlan.TRIAL && repository.consumeTrialLogin(schoolId) == 1) {
            int remaining = s.getTrialLoginLimit() - s.getLoginsUsed() - 1;
            log.info("Trial login used by '{}': {} of {} left", user.getUsername(), Math.max(0, remaining), s.getTrialLoginLimit());
            return LoginDecision.ALLOWED;
        }
        repository.countLogin(schoolId);
        if (!config.isEnforce()) {
            return LoginDecision.ALLOWED;
        }
        boolean admin = user.hasRole("OWNER");
        auditService.log("LOGIN_BLOCKED", "Subscription", s.getId(), (status.isTrial() ? "Free trial used up" : "Subscription expired")
                + ": " + (admin ? "owner limited to the subscription page" : "login refused for " + user.getUsername()));
        return admin ? LoginDecision.ADMIN_RESTRICTED : LoginDecision.DENIED;
    }

    /** Activates a vendor-signed key for this school; the key is then used up. */
    @Transactional
    public SubscriptionStatus activate(String key) {
        LicenseKeyService.License license = licenseKeys.verify(key);
        School school = schoolContext.currentSchool();
        if (!school.getCode().equalsIgnoreCase(license.schoolCode())) {
            throw new BusinessException("This license key was issued for another school (" + license.schoolCode() + ").");
        }
        if (license.expiresOn().isBefore(LocalDate.now())) {
            throw new BusinessException("This license key expired on " + license.expiresOn() + ".");
        }
        if (licenseRepository.existsByLicenseId(license.licenseId())) {
            throw new DuplicateResourceException("This license key has already been used.");
        }
        Subscription s = ensure(school.getId());
        s.setPlan(license.plan());
        s.setExpiresAt(license.expiresOn().atTime(LocalTime.MAX.withNano(0)));
        s.setActivatedAt(LocalDateTime.now());

        SubscriptionLicense record = new SubscriptionLicense();
        record.setSchoolId(school.getId());
        record.setLicenseId(license.licenseId());
        record.setPlan(license.plan());
        record.setExpiresAt(s.getExpiresAt());
        record.setActivatedBy(currentUserService.currentUserReference());
        licenseRepository.save(record);
        auditService.log("SUBSCRIPTION_ACTIVATED", "Subscription", s.getId(),
                license.plan() + " plan activated until " + license.expiresOn() + " (license " + license.licenseId() + ")");
        return new SubscriptionStatus(s, config.isEnforce(), licenseKeys.canVerify());
    }

    /** Vendor: issue a key for a school code. */
    public String issueLicense(String schoolCode, SubscriptionPlan plan, Integer months, LocalDate expiresOn) {
        LocalDate expiry = expiresOn != null ? expiresOn
                : LocalDate.now().plusMonths(months != null && months > 0 ? months : (plan == SubscriptionPlan.YEARLY ? 12 : 1));
        if (!expiry.isAfter(LocalDate.now())) {
            throw new BusinessException("The expiry date must be in the future.");
        }
        return licenseKeys.issue(schoolCode, plan, expiry);
    }

    private Subscription ensure(Long schoolId) {
        return repository.findBySchoolId(schoolId).orElseGet(() -> {
            Subscription s = new Subscription();
            s.setSchoolId(schoolId);
            s.setPlan(SubscriptionPlan.TRIAL);
            s.setTrialLoginLimit(Math.max(0, config.getTrialLogins()));
            s.setLoginsUsed(0);
            s.setTotalLogins(0L);
            return repository.saveAndFlush(s);
        });
    }
}
