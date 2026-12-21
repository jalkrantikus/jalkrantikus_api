package com.jalkrantikus.api.pump.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Optional;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.model.PumpCommand;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.repository.PumpCommandRepository;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import com.jalkrantikus.api.pump.service.CommandAckService.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CommandAckServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-21T10:00:30Z");
    private PumpDeviceRepository devices;
    private PumpCommandRepository commands;
    private CommandAckService service;

    @BeforeEach
    void setUp() {
        devices = mock(PumpDeviceRepository.class);
        commands = mock(PumpCommandRepository.class);
        service = new CommandAckService(devices, commands, JsonMapper.builder().findAndAddModules().build(),
                Clock.fixed(NOW, ZoneOffset.UTC));
        PumpDevice d = new PumpDevice();
        d.setId("pk-1");
        d.setDeviceId("PUMP-001");
        when(devices.findByDeviceId("PUMP-001")).thenReturn(Optional.of(d));
    }

    private Result ack(String body) {
        return service.handle("PUMP-001", body.getBytes());
    }

    @Test
    void receivedMovesSentToAcknowledged() {
        when(commands.transition(eq("c1"), eq("pk-1"), eq(EnumSet.of(CommandStatus.PENDING, CommandStatus.SENT)),
                eq(CommandStatus.ACKNOWLEDGED), eq(NOW), eq(null), eq(null))).thenReturn(1);
        assertEquals(Result.APPLIED, ack("{\"commandId\":\"c1\",\"status\":\"received\"}"));
    }

    @Test
    void doneAndFailedCompleteOpenOrExpiredCommands() {
        var completable = EnumSet.of(CommandStatus.PENDING, CommandStatus.SENT, CommandStatus.ACKNOWLEDGED, CommandStatus.EXPIRED);
        when(commands.transition(eq("c1"), eq("pk-1"), eq(completable), eq(CommandStatus.DONE), eq(NOW), eq(NOW), eq("Motor on")))
                .thenReturn(1);
        assertEquals(Result.APPLIED, ack("{\"commandId\":\"c1\",\"status\":\"DONE\",\"message\":\" Motor on \"}"));

        when(commands.transition(eq("c2"), eq("pk-1"), eq(completable), eq(CommandStatus.FAILED), eq(NOW), eq(NOW), eq("Failed on the pump")))
                .thenReturn(1);
        assertEquals(Result.APPLIED, ack("{\"commandId\":\"c2\",\"status\":\"failed\"}"));
    }

    @Test
    void ackForAnotherPumpsCommandIsRejected() {
        when(commands.findByIdAndPumpDeviceId("someone-elses", "pk-1")).thenReturn(Optional.empty());
        assertEquals(Result.UNKNOWN_COMMAND, ack("{\"commandId\":\"someone-elses\",\"status\":\"done\"}"));
    }

    @Test
    void repeatedAckChangesNothing() {
        when(commands.findByIdAndPumpDeviceId("c1", "pk-1")).thenReturn(Optional.of(new PumpCommand()));
        assertEquals(Result.IGNORED, ack("{\"commandId\":\"c1\",\"status\":\"done\"}"));
    }

    @Test
    void invalidAcksAreDropped() {
        assertEquals(Result.INVALID, ack("not json"));
        assertEquals(Result.INVALID, ack("{\"status\":\"done\"}"));
        assertEquals(Result.INVALID, ack("{\"commandId\":\"c1\",\"status\":\"maybe\"}"));
        assertEquals(Result.UNKNOWN_DEVICE, service.handle("PUMP-999", "{}".getBytes()));
        verify(commands, never()).transition(anyString(), anyString(), any(), any(), any(), any(), any());
    }

    @Test
    void longMessagesAreCut() {
        String longText = "x".repeat(600);
        ack("{\"commandId\":\"c1\",\"status\":\"failed\",\"message\":\"" + longText + "\"}");
        verify(commands).transition(eq("c1"), eq("pk-1"), any(), eq(CommandStatus.FAILED), eq(NOW), eq(NOW),
                eq("x".repeat(CommandAckService.MAX_MESSAGE_LENGTH)));
    }
}
