package com.school.exception;

/** The free trial is used up or the subscription expired; answered with HTTP 402 Payment Required. */
public class SubscriptionRequiredException extends RuntimeException {

    public SubscriptionRequiredException(String message) {
        super(message);
    }
}
