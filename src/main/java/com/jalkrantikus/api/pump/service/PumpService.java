package com.jalkrantikus.api.pump.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.pump.dto.PumpDtos.PumpResponse;
import com.jalkrantikus.api.pump.dto.PumpDtos.RegisterPumpRequest;
import com.jalkrantikus.api.pump.dto.PumpDtos.TelemetryResponse;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import com.jalkrantikus.api.pump.repository.PumpTelemetryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Pump registration and telemetry reads, always scoped to the authenticated owner. */
@Service
public class PumpService {
    static final Duration DEFAULT_HISTORY = Duration.ofHours(24);
    static final Duration MAX_HISTORY = Duration.ofDays(7);

    private final PumpDeviceRepository devices;
    private final PumpTelemetryRepository telemetry;
    private final Clock clock;

    public PumpService(PumpDeviceRepository devices, PumpTelemetryRepository telemetry, Clock clock) {
        this.devices = devices;
        this.telemetry = telemetry;
        this.clock = clock;
    }

    @Transactional
    public PumpResponse register(String userId, RegisterPumpRequest request) {
        String deviceId = request.deviceId().trim();
        if (devices.existsByDeviceId(deviceId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Pump is already registered");
        }
        PumpDevice d = new PumpDevice();
        d.setDeviceId(deviceId);
        d.setOwnerUserId(userId);
        d.setName(request.name() == null || request.name().isBlank() ? null : request.name().trim());
        d.setCreatedAt(clock.instant());
        return PumpResponse.from(devices.save(d));
    }

    @Transactional(readOnly = true)
    public List<PumpResponse> list(String userId) {
        return devices.findByOwnerUserIdOrderByCreatedAtAsc(userId).stream().map(PumpResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TelemetryResponse latest(String userId, String deviceId) {
        PumpDevice d = owned(userId, deviceId);
        return telemetry.findFirstByPumpDeviceIdOrderByRecordedAtDesc(d.getId())
                .map(TelemetryResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No readings received yet"));
    }

    /** Readings between from and to (defaults: last 24 hours), oldest first; the range is limited to 7 days. */
    @Transactional(readOnly = true)
    public List<TelemetryResponse> history(String userId, String deviceId, Instant from, Instant to) {
        PumpDevice d = owned(userId, deviceId);
        Instant[] range = range(from, to);
        return telemetry.findByPumpDeviceIdAndRecordedAtBetweenOrderByRecordedAtAsc(d.getId(), range[0], range[1])
                .stream().map(TelemetryResponse::from).toList();
    }

    public Instant[] range(Instant from, Instant to) {
        Instant end = to != null ? to : clock.instant();
        Instant start = from != null ? from : end.minus(DEFAULT_HISTORY);
        if (start.isAfter(end)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "'from' must be before 'to'");
        }
        if (Duration.between(start, end).compareTo(MAX_HISTORY) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Range must not exceed 7 days");
        }
        return new Instant[] {start, end};
    }

    private PumpDevice owned(String userId, String deviceId) {
        return devices.findByDeviceIdAndOwnerUserId(deviceId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pump not found"));
    }
}
