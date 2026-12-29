package com.school.tenancy;

import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;
import java.util.function.Supplier;

/** The school the current thread works for. Set per request by {@link SchoolScopeFilter} and per school by background jobs. */
public final class SchoolScope {

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private SchoolScope() {
    }

    static Long get() {
        return CURRENT.get();
    }

    /** Null clears it. Whoever sets it must restore it in a finally block. */
    public static void set(Long schoolId) {
        if (schoolId == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(schoolId);
        }
    }

    /** Runs the action for one school. Must wrap transactions, never run inside one of another school. */
    public static <T> T call(Long schoolId, Supplier<T> action) {
        Objects.requireNonNull(schoolId, "schoolId");
        Long before = CURRENT.get();
        if (before != null && !before.equals(schoolId) && TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Cannot switch school inside a transaction");
        }
        CURRENT.set(schoolId);
        try {
            return action.get();
        } finally {
            set(before);
        }
    }

    public static void run(Long schoolId, Runnable action) {
        call(schoolId, () -> {
            action.run();
            return null;
        });
    }
}
