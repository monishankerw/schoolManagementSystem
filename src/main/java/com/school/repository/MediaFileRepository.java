package com.school.repository;

import com.school.entity.MediaFile;
import com.school.entity.enums.ImageSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MediaFileRepository extends JpaRepository<MediaFile, Long> {

    Optional<MediaFile> findByPublicKey(String publicKey);

    @Query("select m from MediaFile m where m.slot = :slot and m.active = true order by m.sortOrder, m.id")
    List<MediaFile> findActiveBySlot(@Param("slot") ImageSlot slot);

    /** Active branding images (everything except photos of people), in display order. */
    @Query("select m from MediaFile m where m.active = true and m.slot not in (com.school.entity.enums.ImageSlot.STUDENT_PHOTO, com.school.entity.enums.ImageSlot.USER_PHOTO) "
            + "order by m.slot, m.sortOrder, m.id")
    List<MediaFile> findActiveBranding();

    @Query("select m from MediaFile m left join fetch m.uploadedBy where (:slot is null or m.slot = :slot) "
            + "and m.slot not in (com.school.entity.enums.ImageSlot.STUDENT_PHOTO, com.school.entity.enums.ImageSlot.USER_PHOTO) order by m.slot, m.sortOrder, m.id")
    List<MediaFile> findBranding(@Param("slot") ImageSlot slot);

    @Query("select coalesce(max(m.sortOrder), 0) from MediaFile m where m.slot = :slot")
    int maxSortOrder(@Param("slot") ImageSlot slot);

    /** Bulk update; clears the persistence context so no stale "active" flags survive in memory. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MediaFile m set m.active = false where m.slot = :slot and m.active = true and m.id <> :keepId")
    int deactivateOthers(@Param("slot") ImageSlot slot, @Param("keepId") Long keepId);
}
