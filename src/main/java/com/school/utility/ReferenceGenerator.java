package com.school.utility;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Human-readable document numbers and unguessable idempotency keys. */
public final class ReferenceGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private ReferenceGenerator() {
    }

    /** Idempotency key embedded in payment forms; the database enforces its uniqueness. */
    public static String idempotencyKey() {
        return UUID.randomUUID().toString();
    }

    /** E.g. RCP-20260415-000123 (sequence is the payment id, so it is unique). */
    public static String receiptNo(LocalDate date, long sequence) {
        return "RCP-" + date.format(YMD) + "-" + String.format("%06d", sequence);
    }

    public static String admissionNo(int year, long sequence) {
        return "ADM" + year + String.format("%05d", sequence);
    }

    public static String applicationNo(int year, long sequence) {
        return "APP" + year + String.format("%05d", sequence);
    }

    public static String employeeCode(long sequence) {
        return "EMP-" + String.format("%04d", sequence);
    }

    /** Random alphanumeric string (no ambiguous characters) for temporary passwords. */
    public static String randomPassword(int length) {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#$%";
        while (true) {
            StringBuilder sb = new StringBuilder(length);
            for (int i = 0; i < length; i++) {
                sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
            }
            // The password policy needs a letter and a digit; draw again when one is missing.
            if (length < 2 || (sb.chars().anyMatch(Character::isLetter) && sb.chars().anyMatch(Character::isDigit))) {
                return sb.toString();
            }
        }
    }
}
