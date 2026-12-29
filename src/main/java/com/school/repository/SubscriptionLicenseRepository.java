package com.school.repository;

import com.school.entity.SubscriptionLicense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubscriptionLicenseRepository extends JpaRepository<SubscriptionLicense, Long> {

    boolean existsByLicenseId(String licenseId);

    @Query("select l from SubscriptionLicense l left join fetch l.activatedBy where l.schoolId = :schoolId order by l.id desc")
    List<SubscriptionLicense> findBySchoolId(@Param("schoolId") Long schoolId);
}
