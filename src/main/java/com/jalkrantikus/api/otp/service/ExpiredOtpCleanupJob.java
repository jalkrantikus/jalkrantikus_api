package com.jalkrantikus.api.otp.service;

import java.time.Clock;

import com.jalkrantikus.api.otp.repository.OtpVerificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically deletes expired OTP records. Expiry is always enforced by {@link DatabaseOtpService}
 * itself; this job only keeps the table small.
 */
@Component
public class ExpiredOtpCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(ExpiredOtpCleanupJob.class);

    private final OtpVerificationRepository repository;
    private final Clock clock;

    public ExpiredOtpCleanupJob(OtpVerificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${otp.cleanup-interval:PT15M}", initialDelayString = "PT1M")
    public void purgeExpired() {
        int removed = repository.deleteExpiredBefore(clock.instant());
        if (removed > 0) {
            log.info("Removed {} expired OTP record(s)", removed);
        }
    }
}
