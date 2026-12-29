package com.school.repository;

import com.school.entity.Employee;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @Query("select e from Employee e where (:type is null or e.employeeType = :type) "
            + "and (:status is null or e.status = :status) "
            + "and (:q is null or lower(e.firstName) like lower(concat('%', :q, '%')) "
            + "or lower(e.lastName) like lower(concat('%', :q, '%')) "
            + "or lower(e.employeeCode) like lower(concat('%', :q, '%')) "
            + "or lower(e.designation) like lower(concat('%', :q, '%')))")
    Page<Employee> search(@Param("q") String q, @Param("type") EmployeeType type,
                          @Param("status") EmployeeStatus status, Pageable pageable);

    List<Employee> findByStatusOrderByFirstNameAsc(EmployeeStatus status);

    Optional<Employee> findByUserId(Long userId);

    List<Employee> findByPhoneIn(java.util.Collection<String> phones);

    boolean existsByEmployeeCodeIgnoreCase(String code);

    boolean existsByEmployeeCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    long countByStatus(EmployeeStatus status);

    @Query("select max(e.id) from Employee e")
    Long findMaxId();

    @Query("select e from Employee e left join fetch e.user where e.id = :id")
    Optional<Employee> findWithUserById(@Param("id") Long id);

    /** Active employees without a login. */
    @Query("select e from Employee e where e.user is null and e.status = com.school.entity.enums.EmployeeStatus.ACTIVE "
            + "and (:q is null or lower(concat(e.firstName, ' ', coalesce(e.lastName, ''))) like lower(concat('%', :q, '%')) "
            + "or lower(e.employeeCode) like lower(concat('%', :q, '%'))) order by e.firstName, e.lastName, e.id")
    Page<Employee> findWithoutLogin(@Param("q") String q, Pageable pageable);
}
