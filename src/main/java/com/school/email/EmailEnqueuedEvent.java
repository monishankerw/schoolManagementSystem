package com.school.email;

/** Published when outbox rows are written; the worker reacts after the transaction commits. */
public record EmailEnqueuedEvent(Long notificationId) {
}
