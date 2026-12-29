package com.school.dto;

import com.school.entity.EmailNotification;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;

import java.time.LocalDateTime;

public record EmailNotificationResponse(Long id, String eventId, EmailTemplateType template, String recipientEmail,
                                        String recipientName, String subject, EmailStatus status, int attempts,
                                        int maxAttempts, LocalDateTime nextAttemptAt, String lastError,
                                        LocalDateTime sentAt, LocalDateTime createdAt) {

    public static EmailNotificationResponse of(EmailNotification n) {
        return new EmailNotificationResponse(n.getId(), n.getEventId(), n.getTemplateKey(), n.getRecipientEmail(),
                n.getRecipientName(), n.getSubject(), n.getStatus(), n.getAttempts(), n.getMaxAttempts(),
                n.getNextAttemptAt(), n.getLastError(), n.getSentAt(), n.getCreatedAt());
    }
}
