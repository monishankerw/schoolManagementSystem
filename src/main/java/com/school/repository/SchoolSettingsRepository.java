package com.school.repository;

import com.school.entity.SchoolSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SchoolSettingsRepository extends JpaRepository<SchoolSettings, Long> {

    /** The row of the current school; Hibernate adds the school to the query. */
    @Query("select s from SchoolSettings s")
    Optional<SchoolSettings> findCurrent();
}
