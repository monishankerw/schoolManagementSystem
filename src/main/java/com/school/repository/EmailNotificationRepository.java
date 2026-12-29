package com.school.repository;

import com.school.entity.EmailNotification;
import com.school.entity.enums.EmailStatus;
import com.school.entity.enums.EmailTemplateType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailNotificationRepository extends JpaRepository<EmailNotification, Long> {

    boolean existsBySchoolIdAndEventId(Long schoolId, String eventId);

    Optional<EmailNotification> findByIdAndSchoolId(Long id, Long schoolId);

    @Query("select n from EmailNotification n where n.schoolId = :schoolId and (:status is null or n.status = :status) "
            + "and (:template is null or n.templateKey = :template) and (:q is null "
            + "or lower(n.recipientEmail) like lower(concat('%', :q, '%')) or lower(n.subject) like lower(concat('%', :q, '%')))")
    Page<EmailNotification> search(@Param("schoolId") Long schoolId, @Param("status") EmailStatus status,
                                   @Param("template") EmailTemplateType template, @Param("q") String q, Pageable pageable);

    @Query("select n.status, count(n) from EmailNotification n where n.schoolId = :schoolId group by n.status")
    List<Object[]> countByStatus(@Param("schoolId") Long schoolId);

    // ---------- Worker: atomic claiming ----------

    /** Due rows: pending and due, or processing with an expired lock (worker crashed). */
    @Query("select n.id from EmailNotification n where (n.status = com.school.entity.enums.EmailStatus.PENDING "
            + "and n.nextAttemptAt <= :now) or (n.status = com.school.entity.enums.EmailStatus.PROCESSING "
            + "and n.lockedUntil < :now) order by n.nextAttemptAt, n.id")
    List<Long> findDueIds(@Param("now") LocalDateTime now, Pageable pageable);

    /**
     * Conditional UPDATE: succeeds (returns 1) for exactly one worker even when several instances race for the same
     * row, because the WHERE clause re-checks the claimable state inside the database.
     */
    @Modifying
    @Query("update EmailNotification n set n.status = com.school.entity.enums.EmailStatus.PROCESSING, "
            + "n.lockedBy = :worker, n.lockedUntil = :until, n.version = n.version + 1 where n.id = :id and "
            + "((n.status = com.school.entity.enums.EmailStatus.PENDING and n.nextAttemptAt <= :now) or "
            + "(n.status = com.school.entity.enums.EmailStatus.PROCESSING and n.lockedUntil < :now))")
    int claim(@Param("id") Long id, @Param("worker") String worker, @Param("now") LocalDateTime now,
              @Param("until") LocalDateTime until);

    /** Completion is only recorded by the worker that still holds the lock. */
    @Modifying
    @Query("update EmailNotification n set n.status = com.school.entity.enums.EmailStatus.SENT, n.sentAt = :now, "
            + "n.attempts = n.attempts + 1, n.providerMessageId = :messageId, n.lastError = null, n.lockedBy = null, "
            + "n.lockedUntil = null, n.version = n.version + 1 where n.id = :id and n.lockedBy = :worker "
            + "and n.status = com.school.entity.enums.EmailStatus.PROCESSING")
    int markSent(@Param("id") Long id, @Param("worker") String worker, @Param("now") LocalDateTime now,
                 @Param("messageId") String messageId);

    @Modifying
    @Query("update EmailNotification n set n.status = :status, n.attempts = n.attempts + 1, n.nextAttemptAt = :next, "
            + "n.lastError = :error, n.lockedBy = null, n.lockedUntil = null, n.version = n.version + 1 "
            + "where n.id = :id and n.lockedBy = :worker and n.status = com.school.entity.enums.EmailStatus.PROCESSING")
    int markFailed(@Param("id") Long id, @Param("worker") String worker, @Param("status") EmailStatus status,
                   @Param("next") LocalDateTime next, @Param("error") String error);

    // ---------- Admin actions ----------

    @Modifying(clearAutomatically = true)
    @Query("update EmailNotification n set n.status = com.school.entity.enums.EmailStatus.PENDING, n.attempts = 0, "
            + "n.nextAttemptAt = :now, n.version = n.version + 1 where n.schoolId = :schoolId "
            + "and n.status = com.school.entity.enums.EmailStatus.FAILED")
    int retryAllFailed(@Param("schoolId") Long schoolId, @Param("now") LocalDateTime now);
}
