package com.jalkrantikus.api.pump.service;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jalkrantikus.api.pump.dto.PumpDtos.TelemetryMessage;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.model.PumpTelemetry;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import com.jalkrantikus.api.pump.repository.PumpTelemetryRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Validates and stores one telemetry message received for a device. Transport-independent (used by the MQTT subscriber). */
@Service
public class TelemetryIngestionService {
    public enum Result { STORED, DUPLICATE, UNKNOWN_DEVICE, INVALID }

    /** Device clocks further ahead than this are not trusted; the server receive time is used instead. */
    static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(TelemetryIngestionService.class);

    private final PumpDeviceRepository devices;
    private final PumpTelemetryRepository telemetry;
    private final ObjectMapper json;
    private final Validator validator;
    private final Clock clock;

    public TelemetryIngestionService(PumpDeviceRepository devices, PumpTelemetryRepository telemetry,
                                     ObjectMapper json, Validator validator, Clock clock) {
        this.devices = devices;
        this.telemetry = telemetry;
        this.json = json;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public Result ingest(String deviceId, byte[] payload) {
        Optional<PumpDevice> found = devices.findByDeviceId(deviceId).filter(PumpDevice::isActive);
        if (found.isEmpty()) {
            log.warn("Dropping telemetry from unregistered or inactive device {}", deviceId);
            return Result.UNKNOWN_DEVICE;
        }
        PumpDevice device = found.get();

        TelemetryMessage message;
        try {
            message = json.readValue(payload, TelemetryMessage.class);
        } catch (IOException e) {
            log.warn("Dropping malformed telemetry JSON from device {}: {}", deviceId, e.getMessage().lines().findFirst().orElse(""));
            return Result.INVALID;
        }
        if (message == null) {
            log.warn("Dropping empty telemetry message from device {}", deviceId);
            return Result.INVALID;
        }
        Set<ConstraintViolation<TelemetryMessage>> violations = validator.validate(message);
        if (!violations.isEmpty()) {
            String details = violations.stream()
                    .map(v -> v.getPropertyPath() + "=" + v.getInvalidValue() + " (" + v.getMessage() + ")")
                    .sorted().collect(Collectors.joining(", "));
            log.warn("Dropping out-of-range telemetry from device {}: {}", deviceId, details);
            return Result.INVALID;
        }

        Instant receivedAt = clock.instant();
        Instant recordedAt = message.ts();
        if (recordedAt == null || recordedAt.isAfter(receivedAt.plus(MAX_CLOCK_SKEW))) {
            recordedAt = receivedAt;
        }

        device.setLastSeenAt(receivedAt);
        devices.save(device);

        if (telemetry.existsByPumpDeviceIdAndRecordedAt(device.getId(), recordedAt)) {
            return Result.DUPLICATE;
        }
        telemetry.save(toEntity(device.getId(), message, recordedAt, receivedAt));
        return Result.STORED;
    }

    private static PumpTelemetry toEntity(String pumpDeviceId, TelemetryMessage m, Instant recordedAt, Instant receivedAt) {
        PumpTelemetry t = new PumpTelemetry();
        t.setPumpDeviceId(pumpDeviceId);
        t.setRecordedAt(recordedAt);
        t.setReceivedAt(receivedAt);
        t.setVoltageR(m.voltageR());
        t.setVoltageY(m.voltageY());
        t.setVoltageB(m.voltageB());
        t.setCurrentR(m.currentR());
        t.setCurrentY(m.currentY());
        t.setCurrentB(m.currentB());
        t.setFrequency(m.frequency());
        t.setFault(m.fault());
        t.setPowerR(m.powerR());
        t.setPowerY(m.powerY());
        t.setPowerB(m.powerB());
        t.setPowerTotal(m.powerTotal());
        return t;
    }
}
