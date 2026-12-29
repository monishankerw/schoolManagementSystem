package com.school.repository;

import com.school.entity.Homework;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HomeworkRepository extends JpaRepository<Homework, Long> {

    /** For teachers: only the sections they teach. */
    @EntityGraph(attributePaths = {"section.schoolClass", "subject", "assignedBy"})
    @Query(value = "select h from Homework h where h.section.id in :sections and (:q is null or lower(h.title) like lower(concat('%', :q, '%')))",
            countQuery = "select count(h) from Homework h where h.section.id in :sections and (:q is null or lower(h.title) like lower(concat('%', :q, '%')))")
    Page<Homework> search(@Param("sections") Collection<Long> sections, @Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"section.schoolClass", "subject", "assignedBy"})
    @Query("select h from Homework h where h.section.id = :section and h.dueDate >= :since order by h.dueDate desc, h.id desc")
    List<Homework> findForSection(@Param("section") Long section, @Param("since") LocalDate since);

    @EntityGraph(attributePaths = {"section.schoolClass", "subject", "assignedBy"})
    @Query("select h from Homework h where h.id = :id")
    Optional<Homework> findDetails(@Param("id") Long id);
}
