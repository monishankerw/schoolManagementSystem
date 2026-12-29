package com.school.entity;

import com.school.entity.enums.*;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "classes")
public class SchoolClass extends SchoolEntity {

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false)
    private Integer numericLevel;

    @Column(length = 255)
    private String description;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getNumericLevel() {
        return numericLevel;
    }

    public void setNumericLevel(Integer numericLevel) {
        this.numericLevel = numericLevel;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
