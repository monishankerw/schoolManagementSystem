package com.school.tenancy;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Tells Hibernate which school's rows a session may see. Without a school nothing is visible and nothing can be saved. */
@Component
public class CurrentSchool implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    /** No school has this id. */
    private static final Long NONE = 0L;

    private final Long fallback;

    /** The fallback exists for tests that call services directly; never set it on a server. */
    public CurrentSchool(@Value("${app.schools.fallback-id:0}") long fallback) {
        this.fallback = fallback > 0 ? fallback : null;
    }

    public Long idOrNull() {
        Long id = SchoolScope.get();
        return id != null ? id : fallback;
    }

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Long id = idOrNull();
        return id != null ? id : NONE;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
