package com.jalkrantikus.api.pump.repository;

import java.util.List;
import java.util.Optional;

import com.jalkrantikus.api.pump.model.PumpDevice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PumpDeviceRepository extends JpaRepository<PumpDevice, String> {
    Optional<PumpDevice> findByDeviceId(String deviceId);
    Optional<PumpDevice> findByDeviceIdAndOwnerUserId(String deviceId, String ownerUserId);
    List<PumpDevice> findByOwnerUserIdOrderByCreatedAtAsc(String ownerUserId);
    boolean existsByDeviceId(String deviceId);
}
