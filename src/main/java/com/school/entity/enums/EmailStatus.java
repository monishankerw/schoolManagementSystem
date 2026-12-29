package com.school.entity.enums;

/** Outbox lifecycle: PENDING -> PROCESSING -> SENT, or back to PENDING (retry) until FAILED. */
public enum EmailStatus {
    PENDING, PROCESSING, SENT, FAILED, CANCELLED
}
