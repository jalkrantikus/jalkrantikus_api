package com.jalkrantikus.api.pump.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.model.PumpTelemetry;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import com.jalkrantikus.api.pump.repository.PumpTelemetryRepository;
import com.jalkrantikus.api.pump.service.TelemetryIngestionService.Result;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TelemetryIngestionServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");
    private static final String VALID = """
            {"ts":"2026-11-20T09:59:00Z","voltageR":231.4,"voltageY":229.8,"voltageB":232.1,
             "currentR":12.3,"currentY":12.1,"currentB":12.6,"frequency":50.0,"fault":0,
             "powerR":2.6,"powerY":2.5,"powerB":2.7,"powerTotal":7.8}""";

    private PumpDeviceRepository devices;
    private PumpTelemetryRepository telemetry;
    private TelemetryIngestionService service;
    private PumpDevice device;

    @BeforeEach
    void setUp() {
        devices = mock(PumpDeviceRepository.class);
        telemetry = mock(PumpTelemetryRepository.class);
        service = new TelemetryIngestionService(devices, telemetry, new ObjectMapper().findAndRegisterModules(),
                Validation.buildDefaultValidatorFactory().getValidator(), Clock.fixed(NOW, ZoneOffset.UTC));
        device = new PumpDevice();
        device.setId("pk-1");
        device.setDeviceId("PUMP-001");
        when(devices.findByDeviceId("PUMP-001")).thenReturn(Optional.of(device));
    }

    private Result ingest(String json) {
        return service.ingest("PUMP-001", json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void storesValidReadingAndUpdatesLastSeen() {
        assertEquals(Result.STORED, ingest(VALID));
        ArgumentCaptor<PumpTelemetry> saved = ArgumentCaptor.forClass(PumpTelemetry.class);
        verify(telemetry).save(saved.capture());
        PumpTelemetry t = saved.getValue();
        assertEquals("pk-1", t.getPumpDeviceId());
        assertEquals(Instant.parse("2026-11-20T09:59:00Z"), t.getRecordedAt());
        assertEquals(NOW, t.getReceivedAt());
        assertEquals(229.8, t.getVoltageY());
        assertEquals(12.6, t.getCurrentB());
        assertEquals(7.8, t.getPowerTotal());
        assertEquals(NOW, device.getLastSeenAt());
    }

    @Test
    void rejectsOutOfRangeValues() {
        assertEquals(Result.INVALID, ingest(VALID.replace("\"voltageR\":231.4", "\"voltageR\":501")));
        assertEquals(Result.INVALID, ingest(VALID.replace("\"currentY\":12.1", "\"currentY\":50.5")));
        assertEquals(Result.INVALID, ingest(VALID.replace("\"frequency\":50.0", "\"frequency\":61")));
        assertEquals(Result.INVALID, ingest(VALID.replace("\"fault\":0", "\"fault\":65536")));
        assertEquals(Result.INVALID, ingest(VALID.replace("\"powerR\":2.6", "\"powerR\":-1")));
        verify(telemetry, never()).save(any());
    }

    @Test
    void rejectsMissingRequiredFieldAndMalformedJson() {
        assertEquals(Result.INVALID, ingest(VALID.replace("\"voltageB\":232.1,", "")));
        assertEquals(Result.INVALID, ingest("not json"));
        assertEquals(Result.INVALID, ingest("null"));
        verify(telemetry, never()).save(any());
    }

    @Test
    void acceptsReadingWithoutPowerOrTimestamp() {
        String json = """
                {"voltageR":0,"voltageY":0,"voltageB":0,"currentR":0,"currentY":0,"currentB":0,"frequency":0,"fault":65535}""";
        assertEquals(Result.STORED, ingest(json));
        ArgumentCaptor<PumpTelemetry> saved = ArgumentCaptor.forClass(PumpTelemetry.class);
        verify(telemetry).save(saved.capture());
        assertEquals(NOW, saved.getValue().getRecordedAt());
        assertEquals(65535, saved.getValue().getFault());
    }

    @Test
    void replacesTimestampFromTheFuture() {
        assertEquals(Result.STORED, ingest(VALID.replace("2026-11-20T09:59:00Z", "2026-11-21T10:00:00Z")));
        ArgumentCaptor<PumpTelemetry> saved = ArgumentCaptor.forClass(PumpTelemetry.class);
        verify(telemetry).save(saved.capture());
        assertEquals(NOW, saved.getValue().getRecordedAt());
    }

    @Test
    void dropsRedeliveredReading() {
        when(telemetry.existsByPumpDeviceIdAndRecordedAt("pk-1", Instant.parse("2026-11-20T09:59:00Z"))).thenReturn(true);
        assertEquals(Result.DUPLICATE, ingest(VALID));
        verify(telemetry, never()).save(any());
    }

    @Test
    void dropsUnknownAndInactiveDevices() {
        assertEquals(Result.UNKNOWN_DEVICE, service.ingest("PUMP-999", VALID.getBytes(StandardCharsets.UTF_8)));
        device.setActive(false);
        assertEquals(Result.UNKNOWN_DEVICE, ingest(VALID));
        verify(telemetry, never()).save(any());
    }
}
