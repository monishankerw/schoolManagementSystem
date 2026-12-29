package com.school.repository;

import com.school.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findBySchoolId(Long schoolId);

    /**
     * Takes one free-trial login if any is left. The condition is evaluated inside the database, so when several
     * people sign in at the same moment at most {@code trialLoginLimit} succeed in total. Returns 1 if a slot was taken.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Subscription s set s.loginsUsed = s.loginsUsed + 1, s.totalLogins = s.totalLogins + 1, "
            + "s.version = s.version + 1 where s.schoolId = :schoolId "
            + "and s.plan = com.school.entity.enums.SubscriptionPlan.TRIAL and s.loginsUsed < s.trialLoginLimit")
    int consumeTrialLogin(@Param("schoolId") Long schoolId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Subscription s set s.totalLogins = s.totalLogins + 1 where s.schoolId = :schoolId")
    int countLogin(@Param("schoolId") Long schoolId);
}
