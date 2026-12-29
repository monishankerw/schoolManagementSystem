package com.school.repository;

import com.school.entity.Student;
import com.school.entity.enums.StudentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    @EntityGraph(attributePaths = {"section", "section.schoolClass", "parent"})
    @Query("select s from Student s where (:status is null or s.status = :status) "
            + "and (:sectionId is null or s.section.id = :sectionId) "
            + "and (:classId is null or s.section.schoolClass.id = :classId) "
            + "and (:q is null or lower(s.firstName) like lower(concat('%', :q, '%')) "
            + "or lower(s.lastName) like lower(concat('%', :q, '%')) "
            + "or lower(s.admissionNo) like lower(concat('%', :q, '%')))")
    Page<Student> search(@Param("q") String q, @Param("classId") Long classId, @Param("sectionId") Long sectionId,
                         @Param("status") StudentStatus status, Pageable pageable);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass left join fetch s.parent "
            + "left join fetch s.user where s.id = :id")
    Optional<Student> findWithDetailsById(@Param("id") Long id);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass "
            + "where sec.id = :sectionId and s.status = com.school.entity.enums.StudentStatus.ACTIVE "
            + "order by s.rollNumber, s.firstName")
    List<Student> findActiveBySection(@Param("sectionId") Long sectionId);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass c left join fetch s.parent "
            + "where c.id = :classId and s.status = com.school.entity.enums.StudentStatus.ACTIVE "
            + "order by sec.name, s.rollNumber, s.firstName")
    List<Student> findActiveByClass(@Param("classId") Long classId);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass where s.parent.id = :parentId order by s.firstName")
    List<Student> findByParentId(@Param("parentId") Long parentId);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass where s.user.id = :userId")
    Optional<Student> findByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.id = :id")
    Optional<Student> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"section", "section.schoolClass"})
    List<Student> findTop5ByOrderByCreatedAtDesc();

    boolean existsByAdmissionNoIgnoreCase(String admissionNo);

    boolean existsBySectionId(Long sectionId);

    /** Locks the student row so two simultaneous registrations cannot both link an account. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s left join fetch s.parent where lower(s.admissionNo) = lower(:admissionNo)")
    Optional<Student> findByAdmissionNoForUpdate(@Param("admissionNo") String admissionNo);

    boolean existsBySectionIdAndRollNumber(Long sectionId, Integer rollNumber);

    boolean existsBySectionIdAndRollNumberAndIdNot(Long sectionId, Integer rollNumber, Long id);

    long countByStatus(StudentStatus status);

    long countBySectionIdAndStatus(Long sectionId, StudentStatus status);

    @Query("select max(s.id) from Student s")
    Long findMaxId();

    /** Rows of [class name, gender, count] of active students, classes in order. */
    @Query("select c.name, s.gender, count(s) from Student s join s.section sec join sec.schoolClass c "
            + "where s.status = com.school.entity.enums.StudentStatus.ACTIVE "
            + "group by c.name, c.numericLevel, s.gender order by c.numericLevel, c.name")
    List<Object[]> countActiveByClassAndGender();

    /** Active students without a login. */
    @Query(value = "select s from Student s join fetch s.section sec join fetch sec.schoolClass where s.user is null "
            + "and s.status = com.school.entity.enums.StudentStatus.ACTIVE and (:q is null "
            + "or lower(concat(s.firstName, ' ', coalesce(s.lastName, ''))) like lower(concat('%', :q, '%')) "
            + "or lower(s.admissionNo) like lower(concat('%', :q, '%'))) order by s.firstName, s.lastName, s.id",
            countQuery = "select count(s) from Student s where s.user is null "
            + "and s.status = com.school.entity.enums.StudentStatus.ACTIVE and (:q is null "
            + "or lower(concat(s.firstName, ' ', coalesce(s.lastName, ''))) like lower(concat('%', :q, '%')) "
            + "or lower(s.admissionNo) like lower(concat('%', :q, '%')))")
    Page<Student> findWithoutLogin(@Param("q") String q, Pageable pageable);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass where s.parent.id in :parentIds "
            + "and s.status = com.school.entity.enums.StudentStatus.ACTIVE order by s.firstName")
    List<Student> findActiveByParentIds(@Param("parentIds") java.util.Collection<Long> parentIds);

    @Query("select s from Student s join fetch s.section sec join fetch sec.schoolClass left join fetch s.parent "
            + "where s.admissionNo in :numbers")
    List<Student> findWithFamilyByAdmissionNos(@Param("numbers") java.util.Collection<String> numbers);
}
