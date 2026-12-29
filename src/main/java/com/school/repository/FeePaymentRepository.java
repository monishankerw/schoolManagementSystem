package com.school.repository;

import com.school.entity.FeePayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FeePaymentRepository extends JpaRepository<FeePayment, Long> {

    Optional<FeePayment> findByPaymentReference(String paymentReference);

    boolean existsByStudentId(Long studentId);

    boolean existsByFeeStructureId(Long feeStructureId);

    @Query("select p.student.id, p.feeStructure.id, coalesce(sum(p.amount), 0) from FeePayment p "
            + "where p.status = com.school.entity.enums.PaymentStatus.SUCCESS and p.feeStructure.academicYear.id = :yearId "
            + "group by p.student.id, p.feeStructure.id")
    List<Object[]> paidPerStudentAndStructure(@Param("yearId") Long yearId);

    @EntityGraph(attributePaths = {"student", "student.section", "student.section.schoolClass", "feeStructure", "collectedBy"})
    @Query("select p from FeePayment p where (:from is null or p.paymentDate >= :from) and (:to is null or p.paymentDate <= :to) "
            + "and (:q is null or lower(p.student.firstName) like lower(concat('%', :q, '%')) "
            + "or lower(p.student.lastName) like lower(concat('%', :q, '%')) "
            + "or lower(p.student.admissionNo) like lower(concat('%', :q, '%')) "
            + "or lower(p.paymentReference) like lower(concat('%', :q, '%')))")
    Page<FeePayment> search(@Param("q") String q, @Param("from") LocalDate from, @Param("to") LocalDate to, Pageable pageable);

    @Query("select p from FeePayment p join fetch p.feeStructure f join fetch f.academicYear left join fetch p.collectedBy "
            + "where p.student.id = :studentId order by p.paymentDate desc, p.id desc")
    List<FeePayment> findByStudentId(@Param("studentId") Long studentId);

    @Query("select p from FeePayment p join fetch p.student s join fetch s.section sec join fetch sec.schoolClass "
            + "join fetch p.feeStructure f join fetch f.academicYear left join fetch p.collectedBy where p.id = :id")
    Optional<FeePayment> findWithDetailsById(@Param("id") Long id);

    @Query("select coalesce(sum(p.amount), 0) from FeePayment p where p.student.id = :studentId "
            + "and p.feeStructure.id = :feeStructureId and p.status = com.school.entity.enums.PaymentStatus.SUCCESS")
    BigDecimal totalPaid(@Param("studentId") Long studentId, @Param("feeStructureId") Long feeStructureId);

    @Query("select p.feeStructure.id, coalesce(sum(p.amount), 0) from FeePayment p where p.student.id = :studentId "
            + "and p.status = com.school.entity.enums.PaymentStatus.SUCCESS group by p.feeStructure.id")
    List<Object[]> totalPaidPerStructure(@Param("studentId") Long studentId);

    @Query("select coalesce(sum(p.amount), 0) from FeePayment p where p.status = com.school.entity.enums.PaymentStatus.SUCCESS "
            + "and p.feeStructure.academicYear.id = :yearId")
    BigDecimal totalCollectedForYear(@Param("yearId") Long yearId);

    @Query("select coalesce(sum(p.amount), 0) from FeePayment p where p.status = com.school.entity.enums.PaymentStatus.SUCCESS "
            + "and p.paymentDate between :from and :to")
    BigDecimal totalCollectedBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Rows of [date, total collected on that date]. */
    @Query("select p.paymentDate, sum(p.amount) from FeePayment p where p.status = com.school.entity.enums.PaymentStatus.SUCCESS "
            + "and p.paymentDate between :from and :to group by p.paymentDate")
    List<Object[]> amountsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select p.paymentMode, coalesce(sum(p.amount), 0) from FeePayment p "
            + "where p.status = com.school.entity.enums.PaymentStatus.SUCCESS and p.paymentDate between :from and :to "
            + "group by p.paymentMode")
    List<Object[]> totalsByMode(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
