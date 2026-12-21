package com.jalkrantikus.api.pump.service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jalkrantikus.api.pump.dto.CommandDtos.CommandAck;
import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.repository.PumpCommandRepository;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Applies a gateway's report about a command (pumps/{deviceId}/acks). A report only counts for a command that
 * was sent to that same device, and only moves the command forward:
 * <ul>
 *   <li>{@code received}: PENDING or SENT → ACKNOWLEDGED</li>
 *   <li>{@code done} / {@code failed}: any open state, or EXPIRED (the gateway did act after all) → DONE / FAILED</li>
 * </ul>
 */
@Service
public class CommandAckService {
    public enum Result { APPLIED, IGNORED, UNKNOWN_DEVICE, UNKNOWN_COMMAND, INVALID }

    static final int MAX_MESSAGE_LENGTH = 500;
    private static final Set<CommandStatus> RECEIVABLE = EnumSet.of(CommandStatus.PENDING, CommandStatus.SENT);
    private static final Set<CommandStatus> COMPLETABLE = EnumSet.of(
            CommandStatus.PENDING, CommandStatus.SENT, CommandStatus.ACKNOWLEDGED, CommandStatus.EXPIRED);
    private static final Logger log = LoggerFactory.getLogger(CommandAckService.class);

    private final PumpDeviceRepository devices;
    private final PumpCommandRepository commands;
    private final ObjectMapper json;
    private final Clock clock;

    public CommandAckService(PumpDeviceRepository devices, PumpCommandRepository commands, ObjectMapper json, Clock clock) {
        this.devices = devices;
        this.commands = commands;
        this.json = json;
        this.clock = clock;
    }

    public Result handle(String deviceId, byte[] payload) {
        Optional<PumpDevice> device = devices.findByDeviceId(deviceId);
        if (device.isEmpty()) {
            log.warn("Dropping command ack from unregistered device {}", deviceId);
            return Result.UNKNOWN_DEVICE;
        }
        CommandAck ack;
        try {
            ack = json.readValue(payload, CommandAck.class);
        } catch (IOException e) {
            log.warn("Dropping malformed command ack from device {}: {}", deviceId, e.getMessage().lines().findFirst().orElse(""));
            return Result.INVALID;
        }
        if (ack == null || ack.commandId() == null || ack.commandId().isBlank() || ack.status() == null) {
            log.warn("Dropping command ack without commandId or status from device {}", deviceId);
            return Result.INVALID;
        }
        String message = truncate(ack.message());
        String pumpDeviceId = device.get().getId();
        Instant now = clock.instant();

        int updated;
        switch (ack.status().trim().toLowerCase(Locale.ROOT)) {
            case "received" -> updated = commands.transition(ack.commandId(), pumpDeviceId, RECEIVABLE,
                    CommandStatus.ACKNOWLEDGED, now, null, message);
            case "done" -> updated = commands.transition(ack.commandId(), pumpDeviceId, COMPLETABLE,
                    CommandStatus.DONE, now, now, message);
            case "failed" -> updated = commands.transition(ack.commandId(), pumpDeviceId, COMPLETABLE,
                    CommandStatus.FAILED, now, now, message == null ? "Failed on the pump" : message);
            default -> {
                log.warn("Dropping command ack with unknown status '{}' from device {}", ack.status(), deviceId);
                return Result.INVALID;
            }
        }
        if (updated > 0) {
            log.info("Command {} on {}: {}", ack.commandId(), deviceId, ack.status());
            return Result.APPLIED;
        }
        if (commands.findByIdAndPumpDeviceId(ack.commandId(), pumpDeviceId).isEmpty()) {
            log.warn("Dropping ack from device {} for a command it was never sent: {}", deviceId, ack.commandId());
            return Result.UNKNOWN_COMMAND;
        }
        // A repeat (QoS 1 redelivery) or a late "received" after the outcome: nothing to change.
        return Result.IGNORED;
    }

    private static String truncate(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.strip();
        return t.length() <= MAX_MESSAGE_LENGTH ? t : t.substring(0, MAX_MESSAGE_LENGTH);
    }
}
