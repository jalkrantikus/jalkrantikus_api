package com.jalkrantikus.api.pump.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.pump.dto.CommandDtos.SendCommandRequest;
import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.model.CommandType;
import com.jalkrantikus.api.pump.model.PumpCommand;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.mqtt.PumpCommandPublisher;
import com.jalkrantikus.api.pump.mqtt.PumpCommandPublisher.CommandPublishException;
import com.jalkrantikus.api.pump.repository.PumpCommandRepository;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

class PumpCommandServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");
    private final ObjectMapper json = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();
    private PumpDeviceRepository devices;
    private PumpCommandRepository commands;
    private PumpCommandPublisher mqtt;
    private ObjectProvider<PumpCommandPublisher> provider;
    private PumpCommandService service;
    private final AtomicReference<PumpCommand> saved = new AtomicReference<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        devices = mock(PumpDeviceRepository.class);
        commands = mock(PumpCommandRepository.class);
        mqtt = mock(PumpCommandPublisher.class);
        provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mqtt);
        service = new PumpCommandService(devices, commands, provider, json, Clock.fixed(NOW, ZoneOffset.UTC));

        PumpDevice d = new PumpDevice();
        d.setId("pk-1");
        d.setDeviceId("PUMP-001");
        d.setOwnerUserId("owner");
        when(devices.findByDeviceIdAndOwnerUserId("PUMP-001", "owner")).thenReturn(Optional.of(d));
        when(commands.save(any())).thenAnswer(x -> {
            saved.set(x.getArgument(0));
            return x.getArgument(0);
        });
        when(commands.findByIdAndPumpDeviceId(anyString(), eq("pk-1"))).thenAnswer(x -> Optional.ofNullable(saved.get()));
    }

    @Test
    void savesThenPublishesCommandWithExpiry() throws Exception {
        var response = service.send("owner", "PUMP-001", new SendCommandRequest("start", null));

        PumpCommand c = saved.get();
        assertEquals(CommandType.START, c.getType());
        assertEquals("owner", c.getIssuedByUserId());
        assertEquals(NOW.plus(Duration.ofMinutes(2)), c.getExpiresAt());
        assertEquals("{}", c.getParams());
        assertEquals(c.getId(), response.commandId());

        var payload = org.mockito.ArgumentCaptor.forClass(byte[].class);
        verify(mqtt).publishCommand(eq("PUMP-001"), payload.capture());
        JsonNode sent = json.readTree(new String(payload.getValue(), StandardCharsets.UTF_8));
        assertEquals(c.getId(), sent.get("commandId").asText());
        assertEquals("START", sent.get("type").asText());
        assertEquals(0, sent.get("params").size());
        assertEquals("2026-12-21T10:00:00Z", sent.get("issuedAt").asText());
        assertEquals("2026-12-21T10:02:00Z", sent.get("expiresAt").asText());
        verify(commands).markSent(c.getId(), NOW, CommandStatus.PENDING, CommandStatus.SENT);
    }

    @Test
    void setIntervalLastsADayAndCarriesSeconds() throws Exception {
        service.send("owner", "PUMP-001", new SendCommandRequest("SET_INTERVAL", Map.of("seconds", 60)));
        assertEquals(NOW.plus(Duration.ofHours(24)), saved.get().getExpiresAt());
        assertEquals("{\"seconds\":60}", saved.get().getParams());
    }

    @Test
    void refusesBadTypesAndParams() {
        assertBad(new SendCommandRequest("EXPLODE", null));
        assertBad(new SendCommandRequest("STOP", Map.of("force", true)));
        assertBad(new SendCommandRequest("SET_INTERVAL", null));
        assertBad(new SendCommandRequest("SET_INTERVAL", Map.of("seconds", 5)));
        assertBad(new SendCommandRequest("SET_INTERVAL", Map.of("seconds", 3601)));
        assertBad(new SendCommandRequest("SET_INTERVAL", Map.of("seconds", 60.5)));
        assertBad(new SendCommandRequest("SET_INTERVAL", Map.of("seconds", "60")));
        Map<String, Object> extra = new HashMap<>(Map.of("seconds", 60, "other", 1));
        assertBad(new SendCommandRequest("SET_INTERVAL", extra));
        verify(commands, never()).save(any());
        verify(mqtt, never()).publishCommand(anyString(), any());
    }

    private void assertBad(SendCommandRequest r) {
        ApiException e = assertThrows(ApiException.class, () -> service.send("owner", "PUMP-001", r));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void onlyTheOwnerCanSend() {
        ApiException e = assertThrows(ApiException.class,
                () -> service.send("someone-else", "PUMP-001", new SendCommandRequest("STOP", null)));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        verify(mqtt, never()).publishCommand(anyString(), any());
    }

    @Test
    void limitsCommandsPerMinute() {
        when(commands.countByPumpDeviceIdAndCreatedAtAfter("pk-1", NOW.minusSeconds(60)))
                .thenReturn((long) PumpCommandService.MAX_PER_MINUTE);
        ApiException e = assertThrows(ApiException.class,
                () -> service.send("owner", "PUMP-001", new SendCommandRequest("STOP", null)));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatus());
        verify(mqtt, never()).publishCommand(anyString(), any());
    }

    @Test
    void brokerDownMarksCommandFailedAnd503() {
        org.mockito.Mockito.doThrow(new CommandPublishException("not connected", null))
                .when(mqtt).publishCommand(anyString(), any());
        ApiException e = assertThrows(ApiException.class,
                () -> service.send("owner", "PUMP-001", new SendCommandRequest("STOP", null)));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        verify(commands).transition(eq(saved.get().getId()), eq("pk-1"), eq(List.of(CommandStatus.PENDING)),
                eq(CommandStatus.FAILED), eq(null), eq(NOW), anyString());
        verify(commands, never()).markSent(anyString(), any(), any(), any());
    }

    @Test
    void mqttDisabledIs503() {
        when(provider.getIfAvailable()).thenReturn(null);
        ApiException e = assertThrows(ApiException.class,
                () -> service.send("owner", "PUMP-001", new SendCommandRequest("STOP", null)));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
    }
}
