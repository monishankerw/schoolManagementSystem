package com.school.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.school.entity.Parent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ParentRepository extends JpaRepository<Parent, Long> {

    Optional<Parent> findByUserId(Long userId);

    Optional<Parent> findFirstByPrimaryPhone(String primaryPhone);

    /** Parents without a login who have a child studying here. */
    @Query("select p from Parent p where p.user is null and exists (select 1 from Student s where s.parent = p "
            + "and s.status = com.school.entity.enums.StudentStatus.ACTIVE) and (:q is null "
            + "or lower(p.fatherName) like lower(concat('%', :q, '%')) or lower(p.motherName) like lower(concat('%', :q, '%')) "
            + "or lower(p.guardianName) like lower(concat('%', :q, '%')) or p.primaryPhone like concat('%', :q, '%')) "
            + "order by p.fatherName, p.motherName, p.id")
    Page<Parent> findWithoutLogin(@Param("q") String q, Pageable pageable);
}
