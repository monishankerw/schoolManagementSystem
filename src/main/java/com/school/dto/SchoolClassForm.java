package com.school.dto;

import com.school.entity.enums.*;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

public class SchoolClassForm {

    private Long id;

    @NotBlank(message = "Class name is required")
    @Size(max = 40)
    private String name;

    @NotNull(message = "Level is required")
    @Min(0)
    @Max(99)
    private Integer numericLevel;

    @Size(max = 255)
    private String description;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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
