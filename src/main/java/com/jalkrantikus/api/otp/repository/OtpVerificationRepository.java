package com.jalkrantikus.api.otp.repository;

import java.time.Instant;
import java.util.Optional;

import com.jalkrantikus.api.otp.model.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, String> {
    Optional<OtpVerification> findFirstByMobileNumberAndVerifiedFalseOrderByCreatedAtDesc(String mobileNumber);

    /** Removes OTP records that expired before {@code cutoff}; replaces MongoDB's TTL index. */
    @Transactional
    @Modifying
    @Query("delete from OtpVerification o where o.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
