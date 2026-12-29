package com.school.repository;

import com.school.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    /** Files of people; attachments of homework are listed with the homework. */
    @EntityGraph(attributePaths = {"student", "employee", "uploadedBy"})
    @Query(value = "select d from Document d left join d.student s left join d.employee e where d.homework is null and (:q is null "
            + "or lower(d.title) like lower(concat('%', :q, '%')) or lower(concat(s.firstName, ' ', coalesce(s.lastName, ''))) like lower(concat('%', :q, '%')) "
            + "or lower(concat(e.firstName, ' ', coalesce(e.lastName, ''))) like lower(concat('%', :q, '%')))",
            countQuery = "select count(d) from Document d left join d.student s left join d.employee e where d.homework is null and (:q is null "
            + "or lower(d.title) like lower(concat('%', :q, '%')) or lower(concat(s.firstName, ' ', coalesce(s.lastName, ''))) like lower(concat('%', :q, '%')) "
            + "or lower(concat(e.firstName, ' ', coalesce(e.lastName, ''))) like lower(concat('%', :q, '%')))")
    Page<Document> search(@Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"student", "employee", "uploadedBy"})
    @Query("select d from Document d where d.student.id in :ids order by d.id desc")
    List<Document> findByStudents(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = {"student", "employee", "uploadedBy"})
    @Query("select d from Document d where d.employee.id = :id order by d.id desc")
    List<Document> findByEmployee(@Param("id") Long id);

    @Query("select d from Document d where d.homework.id in :ids")
    List<Document> findByHomework(@Param("ids") Collection<Long> ids);
}
