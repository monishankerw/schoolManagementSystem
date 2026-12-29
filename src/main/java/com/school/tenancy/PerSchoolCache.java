package com.school.tenancy;

import com.school.utility.CachedValue;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** A {@link CachedValue} for each school, so one school never gets another one's cached data. */
public final class PerSchoolCache<T> {

    private final Map<Long, CachedValue<T>> values = new ConcurrentHashMap<>();
    private final CurrentSchool currentSchool;
    private final Duration ttl;
    private final Supplier<T> loader;

    public PerSchoolCache(CurrentSchool currentSchool, Duration ttl, Supplier<T> loader) {
        this.currentSchool = currentSchool;
        this.ttl = ttl;
        this.loader = loader;
    }

    public T get() {
        return value().get();
    }

    public void invalidate() {
        value().invalidate();
    }

    private CachedValue<T> value() {
        return values.computeIfAbsent(currentSchool.resolveCurrentTenantIdentifier(), id -> new CachedValue<>(ttl, loader));
    }
}
