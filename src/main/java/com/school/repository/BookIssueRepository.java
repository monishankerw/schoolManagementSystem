package com.school.repository;

import com.school.entity.BookIssue;
import com.school.entity.enums.BookIssueStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookIssueRepository extends JpaRepository<BookIssue, Long> {

    @EntityGraph(attributePaths = {"book", "student", "employee"})
    @Query("select i from BookIssue i where (:status is null or i.status = :status) and (:q is null "
            + "or lower(i.book.title) like lower(concat('%', :q, '%')) or lower(i.book.isbn) like lower(concat('%', :q, '%')))")
    Page<BookIssue> search(@Param("q") String q, @Param("status") BookIssueStatus status, Pageable pageable);

    @Query("select i from BookIssue i join fetch i.book left join fetch i.student left join fetch i.employee where i.id = :id")
    Optional<BookIssue> findWithDetailsById(@Param("id") Long id);

    @Query("select i from BookIssue i join fetch i.book where i.employee.id = :employeeId order by i.issueDate desc")
    List<BookIssue> findByEmployeeId(@Param("employeeId") Long employeeId);

    @Query("select i from BookIssue i join fetch i.book where i.student.id = :studentId order by i.issueDate desc")
    List<BookIssue> findByStudentId(@Param("studentId") Long studentId);

    long countByStatus(BookIssueStatus status);

    long countByStatusAndDueDateBefore(BookIssueStatus status, LocalDate date);

    long countByStudentIdAndStatus(Long studentId, BookIssueStatus status);

    long countByEmployeeIdAndStatus(Long employeeId, BookIssueStatus status);

    boolean existsByBookIdAndStudentIdAndStatus(Long bookId, Long studentId, BookIssueStatus status);

    boolean existsByBookIdAndEmployeeIdAndStatus(Long bookId, Long employeeId, BookIssueStatus status);

    /** Issue register search: status filter, overdue-only flag and free text over book and borrower. */
    @EntityGraph(attributePaths = {"book", "student", "employee"})
    @Query(value = "select i from BookIssue i join i.book b left join i.student s left join i.employee e "
            + "where (:status is null or i.status = :status) "
            + "and (:overdue = false or (i.status = com.school.entity.enums.BookIssueStatus.ISSUED and i.dueDate < :today)) "
            + "and (:q is null or lower(b.title) like lower(concat('%', :q, '%')) or lower(b.isbn) like lower(concat('%', :q, '%')) "
            + "or lower(s.firstName) like lower(concat('%', :q, '%')) or lower(s.lastName) like lower(concat('%', :q, '%')) "
            + "or lower(s.admissionNo) like lower(concat('%', :q, '%')) or lower(e.firstName) like lower(concat('%', :q, '%')) "
            + "or lower(e.lastName) like lower(concat('%', :q, '%')) or lower(e.employeeCode) like lower(concat('%', :q, '%')))",
            countQuery = "select count(i) from BookIssue i join i.book b left join i.student s left join i.employee e "
            + "where (:status is null or i.status = :status) "
            + "and (:overdue = false or (i.status = com.school.entity.enums.BookIssueStatus.ISSUED and i.dueDate < :today)) "
            + "and (:q is null or lower(b.title) like lower(concat('%', :q, '%')) or lower(b.isbn) like lower(concat('%', :q, '%')) "
            + "or lower(s.firstName) like lower(concat('%', :q, '%')) or lower(s.lastName) like lower(concat('%', :q, '%')) "
            + "or lower(s.admissionNo) like lower(concat('%', :q, '%')) or lower(e.firstName) like lower(concat('%', :q, '%')) "
            + "or lower(e.lastName) like lower(concat('%', :q, '%')) or lower(e.employeeCode) like lower(concat('%', :q, '%')))")
    Page<BookIssue> searchRegister(@Param("q") String q, @Param("status") BookIssueStatus status,
                                   @Param("overdue") boolean overdue, @Param("today") LocalDate today, Pageable pageable);

    @Query("select i from BookIssue i join fetch i.book left join fetch i.student left join fetch i.employee "
            + "where i.status = com.school.entity.enums.BookIssueStatus.ISSUED and i.dueDate < :today order by i.dueDate")
    List<BookIssue> findOverdue(@Param("today") LocalDate today);

    long countByBookIdAndStatus(Long bookId, BookIssueStatus status);

    boolean existsByBookId(Long bookId);
}
