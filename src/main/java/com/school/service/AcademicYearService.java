package com.school.service;

import com.school.tenancy.CurrentSchool;
import com.school.tenancy.PerSchoolCache;
import java.time.Duration;
import com.school.dto.AcademicYearForm;
import com.school.entity.AcademicYear;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.AcademicYearRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AcademicYearService {

    private final AcademicYearRepository repository;
    private final AuditService auditService;
    private final PerSchoolCache<AcademicYear> cached;

    public AcademicYearService(AcademicYearRepository repository, AuditService auditService,
                               CurrentSchool currentSchool) {
        this.repository = repository;
        this.auditService = auditService;
        this.cached = new PerSchoolCache<>(currentSchool, Duration.ofSeconds(60), () -> repository.findFirstByCurrentTrue().orElse(null));
    }

    /** Current year for reading its id, name and dates, from memory (detached). */
    public Optional<AcademicYear> findCurrent() {
        return Optional.ofNullable(cached.get());
    }

    @Transactional(readOnly = true)
    public AcademicYear requireCurrent() {
        return repository.findFirstByCurrentTrue().orElseThrow(() -> new BusinessException(
                "No current academic year is configured. Set one under Settings > Academic years."));
    }

    @Transactional(readOnly = true)
    public List<AcademicYear> findAll() {
        return repository.findAllByOrderByStartDateDesc();
    }

    @Transactional(readOnly = true)
    public AcademicYear get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Academic year", id));
    }

    @Transactional
    public AcademicYear save(AcademicYearForm form) {
        if (!form.getEndDate().isAfter(form.getStartDate())) {
            throw new BusinessException("End date must be after start date.");
        }
        boolean exists = form.getId() == null
                ? repository.existsByNameIgnoreCase(form.getName())
                : repository.existsByNameIgnoreCaseAndIdNot(form.getName(), form.getId());
        if (exists) {
            throw new DuplicateResourceException("Academic year " + form.getName() + " already exists.");
        }
        AcademicYear year = form.getId() == null ? new AcademicYear() : get(form.getId());
        year.setName(form.getName().trim());
        year.setStartDate(form.getStartDate());
        year.setEndDate(form.getEndDate());
        if (form.isCurrent()) {
            repository.clearCurrent();
            year.setCurrent(true);
        } else if (year.isNew()) {
            year.setCurrent(false);
        }
        AcademicYear saved = repository.save(year);
        cached.invalidate();
        auditService.log(form.getId() == null ? "CREATE" : "UPDATE", "AcademicYear", saved.getId(), saved.getName());
        return saved;
    }

    @Transactional
    public void makeCurrent(Long id) {
        AcademicYear year = get(id);
        repository.clearCurrent();
        year.setCurrent(true);
        cached.invalidate();
        auditService.log("UPDATE", "AcademicYear", id, "Set as current year: " + year.getName());
    }
}
