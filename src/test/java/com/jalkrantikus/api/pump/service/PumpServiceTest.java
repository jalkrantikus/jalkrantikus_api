package com.jalkrantikus.api.pump.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.pump.dto.PumpDtos.RegisterPumpRequest;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import com.jalkrantikus.api.pump.repository.PumpTelemetryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PumpServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");
    private PumpDeviceRepository devices;
    private PumpTelemetryRepository telemetry;
    private PumpService service;

    @BeforeEach
    void setUp() {
        devices = mock(PumpDeviceRepository.class);
        telemetry = mock(PumpTelemetryRepository.class);
        service = new PumpService(devices, telemetry, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void registersPumpToAuthenticatedUser() {
        when(devices.save(any())).thenAnswer(x -> x.getArgument(0));
        var pump = service.register("user-1", new RegisterPumpRequest("PUMP-001", " Well pump "));
        assertEquals("PUMP-001", pump.deviceId());
        assertEquals("Well pump", pump.name());
        assertEquals(NOW, pump.createdAt());
    }

    @Test
    void refusesAlreadyRegisteredDevice() {
        when(devices.existsByDeviceId("PUMP-001")).thenReturn(true);
        ApiException e = assertThrows(ApiException.class, () -> service.register("user-2", new RegisterPumpRequest("PUMP-001", null)));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        verify(devices, never()).save(any());
    }

    @Test
    void hidesOtherUsersPumps() {
        PumpDevice d = new PumpDevice();
        d.setId("pk-1");
        when(devices.findByDeviceIdAndOwnerUserId("PUMP-001", "owner")).thenReturn(Optional.of(d));
        ApiException e = assertThrows(ApiException.class, () -> service.latest("someone-else", "PUMP-001"));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        verify(telemetry, never()).findFirstByPumpDeviceIdOrderByRecordedAtDesc(any());
    }

    @Test
    void historyRangeDefaultsToLastDayAndIsLimited() {
        Instant[] range = service.range(null, null);
        assertEquals(NOW.minusSeconds(86400), range[0]);
        assertEquals(NOW, range[1]);
        assertThrows(ApiException.class, () -> service.range(NOW.minusSeconds(8 * 86400), NOW));
        assertThrows(ApiException.class, () -> service.range(NOW, NOW.minusSeconds(1)));
    }
}
