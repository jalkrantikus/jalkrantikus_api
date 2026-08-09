package com.jalkrantikus.api.otp.repository;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.jalkrantikus.api.otp.model.OtpVerification;
public interface OtpVerificationRepository extends MongoRepository<OtpVerification,String> {
    Optional<OtpVerification> findFirstByMobileNumberAndVerifiedFalseOrderByCreatedAtDesc(String mobileNumber);
}
