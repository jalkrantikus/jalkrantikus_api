package com.jalkrantikus.api.pump.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.jalkrantikus.api.pump.model.PumpTelemetry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PumpTelemetryRepository extends JpaRepository<PumpTelemetry, Long> {
    boolean existsByPumpDeviceIdAndRecordedAt(String pumpDeviceId, Instant recordedAt);
    Optional<PumpTelemetry> findFirstByPumpDeviceIdOrderByRecordedAtDesc(String pumpDeviceId);
    List<PumpTelemetry> findByPumpDeviceIdAndRecordedAtBetweenOrderByRecordedAtAsc(String pumpDeviceId, Instant from, Instant to);
}
