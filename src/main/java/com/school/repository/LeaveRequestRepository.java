package com.school.repository;

import com.school.entity.LeaveRequest;
import com.school.entity.enums.LeaveStatus;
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

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    @EntityGraph(attributePaths = {"employee", "student.section.schoolClass", "decidedBy"})
    @Query("select l from LeaveRequest l where l.employee.id = :id order by l.fromDate desc, l.id desc")
    List<LeaveRequest> findByEmployee(@Param("id") Long employeeId);

    @EntityGraph(attributePaths = {"employee", "student.section.schoolClass", "decidedBy"})
    @Query("select l from LeaveRequest l where l.student.id in :ids order by l.fromDate desc, l.id desc")
    List<LeaveRequest> findByStudents(@Param("ids") Collection<Long> studentIds);

    /** All requests of the school. */
    @EntityGraph(attributePaths = {"employee", "student.section.schoolClass", "decidedBy"})
    @Query(value = "select l from LeaveRequest l where (:status is null or l.status = :status)",
            countQuery = "select count(l) from LeaveRequest l where (:status is null or l.status = :status)")
    Page<LeaveRequest> findAllWith(@Param("status") LeaveStatus status, Pageable pageable);

    /** Requests for the students of these sections (class teachers). */
    @EntityGraph(attributePaths = {"employee", "student.section.schoolClass", "decidedBy"})
    @Query(value = "select l from LeaveRequest l where l.student.section.id in :sections and (:status is null or l.status = :status)",
            countQuery = "select count(l) from LeaveRequest l where l.student.section.id in :sections and (:status is null or l.status = :status)")
    Page<LeaveRequest> findOfSections(@Param("sections") Collection<Long> sections, @Param("status") LeaveStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"employee.user", "student.user", "student.parent.user", "student.section"})
    @Query("select l from LeaveRequest l where l.id = :id")
    Optional<LeaveRequest> findDetails(@Param("id") Long id);

    @Query("select count(l) > 0 from LeaveRequest l where (l.employee.id = :employee or l.student.id = :student) "
            + "and l.status in (com.school.entity.enums.LeaveStatus.PENDING, com.school.entity.enums.LeaveStatus.APPROVED) "
            + "and l.fromDate <= :to and l.toDate >= :from")
    boolean overlaps(@Param("employee") Long employeeId, @Param("student") Long studentId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select l.student.id from LeaveRequest l where l.student.id in :ids and :day between l.fromDate and l.toDate "
            + "and l.status = com.school.entity.enums.LeaveStatus.APPROVED")
    List<Long> studentsOnLeave(@Param("ids") Collection<Long> ids, @Param("day") LocalDate day);
}
