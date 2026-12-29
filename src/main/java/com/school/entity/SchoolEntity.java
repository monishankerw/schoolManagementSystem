package com.school.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.TenantId;

/**
 * Base of everything that belongs to one school. Hibernate sets the school on insert and adds "of this school" to
 * every query, lookup by id, update and delete, so a repository method cannot return another school's rows.
 * Native SQL and JDBC are NOT covered: they must filter by school_id themselves.
 */
@MappedSuperclass
public abstract class SchoolEntity extends BaseEntity {

    @TenantId
    @Column(name = "school_id", nullable = false, updatable = false)
    private Long schoolId;

    public Long getSchoolId() {
        return schoolId;
    }
}
