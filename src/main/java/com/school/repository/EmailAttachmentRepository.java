package com.school.repository;

import com.school.entity.EmailAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EmailAttachmentRepository extends JpaRepository<EmailAttachment, Long> {

    @Query("select a from EmailAttachment a where a.notification.id = :notificationId order by a.id")
    List<EmailAttachment> findByNotificationId(@Param("notificationId") Long notificationId);
}
