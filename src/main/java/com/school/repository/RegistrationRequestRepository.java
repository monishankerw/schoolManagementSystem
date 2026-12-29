package com.school.repository;

import com.school.entity.RegistrationRequest;
import com.school.entity.enums.RequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Long> {

    Page<RegistrationRequest> findByStatusOrderByIdAsc(RequestStatus status, Pageable pageable);

    long countByStatus(RequestStatus status);

    boolean existsByUsernameIgnoreCaseAndStatus(String username, RequestStatus status);

    /** Locked, so two owners cannot decide the same request twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RegistrationRequest r where r.id = :id")
    Optional<RegistrationRequest> findByIdForUpdate(@Param("id") Long id);
}
