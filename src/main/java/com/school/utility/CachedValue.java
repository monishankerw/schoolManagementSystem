package com.school.utility;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * One value kept in memory for a short time, for data that every page needs and that rarely changes. Without it each
 * page pays a round trip to the database per value. {@link #invalidate()} makes a change visible at once on this
 * server; other servers see it when the time is up. Nulls are never kept.
 */
public final class CachedValue<T> {

    private record Entry<T>(T value, long expiresAt) {
    }

    private final long ttlNanos;
    private final Supplier<T> loader;
    private Entry<T> entry;
    private long generation;

    public CachedValue(Duration ttl, Supplier<T> loader) {
        this.ttlNanos = ttl.toNanos();
        this.loader = loader;
    }

    public T get() {
        long startedAt;
        synchronized (this) {
            if (entry != null && System.nanoTime() - entry.expiresAt() < 0) {
                return entry.value();
            }
            startedAt = generation;
        }
        T value = loader.get();
        synchronized (this) {
            // A value read before a concurrent change was committed must not be kept.
            if (value != null && generation == startedAt) {
                entry = new Entry<>(value, System.nanoTime() + ttlNanos);
            }
        }
        return value;
    }

    /** Forgets the value now and, inside a transaction, again once the change is committed or rolled back. */
    public void invalidate() {
        clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    clear();
                }
            });
        }
    }

    private synchronized void clear() {
        entry = null;
        generation++;
    }
}
