package com.school.service;

import com.school.entity.School;
import com.school.exception.BusinessException;
import com.school.repository.SchoolRepository;
import com.school.tenancy.CurrentSchool;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** The school of the current request or job (see {@link com.school.tenancy.SchoolScope}). */
@Component
public class SchoolContext {

    private final SchoolRepository schoolRepository;
    private final CurrentSchool currentSchool;

    public SchoolContext(SchoolRepository schoolRepository, CurrentSchool currentSchool) {
        this.schoolRepository = schoolRepository;
        this.currentSchool = currentSchool;
    }

    public Long currentSchoolId() {
        Long id = currentSchool.idOrNull();
        if (id == null) {
            throw new BusinessException("Choose your school first.");
        }
        return id;
    }

    /** Empty while the visitor has not chosen a school yet. */
    @Transactional(readOnly = true)
    public Optional<School> findCurrentSchool() {
        Long id = currentSchool.idOrNull();
        return id == null ? Optional.empty() : schoolRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public School currentSchool() {
        return school(currentSchoolId());
    }

    @Transactional(readOnly = true)
    public School school(Long schoolId) {
        return schoolRepository.findById(schoolId)
                .orElseThrow(() -> new BusinessException("School " + schoolId + " not found"));
    }
}
