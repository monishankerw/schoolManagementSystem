package com.school.repository;

import com.school.entity.OtpCode;
import com.school.entity.enums.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {

    Optional<OtpCode> findFirstByUserIdAndPurposeAndConsumedAtIsNullOrderByIdDesc(Long userId, OtpPurpose purpose);

    @Modifying
    @Query("update OtpCode o set o.consumedAt = :now where o.user.id = :userId and o.purpose = :purpose and o.consumedAt is null")
    int invalidate(@Param("userId") Long userId, @Param("purpose") OtpPurpose purpose, @Param("now") LocalDateTime now);
}
