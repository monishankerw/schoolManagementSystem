package com.school.repository;

import com.school.entity.EmailTemplate;
import com.school.entity.enums.EmailTemplateType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {

    Optional<EmailTemplate> findBySchoolIdAndTemplateKey(Long schoolId, EmailTemplateType templateKey);

    List<EmailTemplate> findBySchoolId(Long schoolId);
}
