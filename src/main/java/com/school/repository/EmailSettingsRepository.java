package com.school.repository;

import com.school.entity.EmailSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailSettingsRepository extends JpaRepository<EmailSettings, Long> {

    Optional<EmailSettings> findBySchoolId(Long schoolId);
}
