package com.jalkrantikus.api.pump.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.pump.dto.CommandDtos.CommandMessage;
import com.jalkrantikus.api.pump.dto.CommandDtos.CommandResponse;
import com.jalkrantikus.api.pump.dto.CommandDtos.SendCommandRequest;
import com.jalkrantikus.api.pump.model.CommandStatus;
import com.jalkrantikus.api.pump.model.CommandType;
import com.jalkrantikus.api.pump.model.PumpCommand;
import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.mqtt.PumpCommandPublisher;
import com.jalkrantikus.api.pump.mqtt.PumpCommandPublisher.CommandPublishException;
import com.jalkrantikus.api.pump.repository.PumpCommandRepository;
import com.jalkrantikus.api.pump.repository.PumpDeviceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Sends commands to the authenticated owner's pumps and reports their status.
 * A command is saved first (PENDING), then published; the broker's acceptance makes it SENT, and the gateway's
 * acks ({@link CommandAckService}) move it on. The broker queues it while the gateway is offline, until it expires.
 */
@Service
public class PumpCommandService {
    /** Commands one pump accepts per minute, so a held-down button can't flood the gateway. */
    static final int MAX_PER_MINUTE = 5;
    static final int HISTORY_SIZE = 50;
    private static final Logger log = LoggerFactory.getLogger(PumpCommandService.class);
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final PumpDeviceRepository devices;
    private final PumpCommandRepository commands;
    private final ObjectProvider<PumpCommandPublisher> publisher;
    private final ObjectMapper json;
    private final Clock clock;

    public PumpCommandService(PumpDeviceRepository devices, PumpCommandRepository commands,
                              ObjectProvider<PumpCommandPublisher> publisher, ObjectMapper json, Clock clock) {
        this.devices = devices;
        this.commands = commands;
        this.publisher = publisher;
        this.json = json;
        this.clock = clock;
    }

    public CommandResponse send(String userId, String deviceId, SendCommandRequest request) {
        PumpDevice device = owned(userId, deviceId);
        if (!device.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "Pump is inactive");
        }
        CommandType type = parseType(request.type());
        Map<String, Object> params = validParams(type, request.params());

        // Whole seconds, so gateways can parse issuedAt/expiresAt with one fixed format (2026-12-21T10:00:00Z).
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        if (commands.countByPumpDeviceIdAndCreatedAtAfter(device.getId(), now.minus(Duration.ofMinutes(1))) >= MAX_PER_MINUTE) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many commands for this pump; wait a minute");
        }

        PumpCommand c = new PumpCommand();
        c.setId(UUID.randomUUID().toString());
        c.setPumpDeviceId(device.getId());
        c.setIssuedByUserId(userId);
        c.setType(type);
        c.setParams(write(params));
        c.setStatus(CommandStatus.PENDING);
        c.setCreatedAt(now);
        c.setExpiresAt(now.plus(type.validity()));
        commands.save(c);

        PumpCommandPublisher mqtt = publisher.getIfAvailable();
        if (mqtt == null) {
            fail(c, "MQTT is disabled on this server");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Pump messaging is not enabled on this server");
        }
        byte[] payload = write(new CommandMessage(c.getId(), type.name(), params, now, c.getExpiresAt())).getBytes(StandardCharsets.UTF_8);
        try {
            mqtt.publishCommand(device.getDeviceId(), payload);
        } catch (CommandPublishException e) {
            log.warn("Command {} {} to {} not sent: {}", c.getId(), type, device.getDeviceId(), e.getMessage());
            fail(c, "Could not reach the message broker");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Could not reach the pump messaging service, please try again");
        }
        commands.markSent(c.getId(), clock.instant(), CommandStatus.PENDING, CommandStatus.SENT);
        log.info("Command {} {} sent to {}", c.getId(), type, device.getDeviceId());
        return get(device, c.getId());
    }

    public CommandResponse status(String userId, String deviceId, String commandId) {
        return get(owned(userId, deviceId), commandId);
    }

    /** The pump's most recent commands, newest first. */
    public List<CommandResponse> recent(String userId, String deviceId) {
        PumpDevice device = owned(userId, deviceId);
        return commands.findByPumpDeviceIdOrderByCreatedAtDesc(device.getId(), PageRequest.of(0, HISTORY_SIZE))
                .stream().map(this::toResponse).toList();
    }

    private CommandResponse get(PumpDevice device, String commandId) {
        return commands.findByIdAndPumpDeviceId(commandId, device.getId())
                .map(this::toResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Command not found"));
    }

    private void fail(PumpCommand c, String reason) {
        Instant now = clock.instant();
        commands.transition(c.getId(), c.getPumpDeviceId(), List.of(CommandStatus.PENDING), CommandStatus.FAILED,
                null, now, reason);
    }

    static CommandType parseType(String raw) {
        try {
            return CommandType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            String allowed = Arrays.stream(CommandType.values()).map(Enum::name).collect(Collectors.joining(", "));
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown command type; use one of: " + allowed);
        }
    }

    /** The params a command type takes, checked and normalised; everything else is refused. */
    static Map<String, Object> validParams(CommandType type, Map<String, Object> params) {
        Map<String, Object> p = params == null ? Map.of() : params;
        if (type == CommandType.SET_INTERVAL) {
            String rule = "SET_INTERVAL needs params {\"seconds\": " + CommandType.MIN_INTERVAL_SECONDS + "-"
                    + CommandType.MAX_INTERVAL_SECONDS + "}";
            Object seconds = p.get("seconds");
            if (p.size() != 1 || !(seconds instanceof Integer || seconds instanceof Long)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, rule);
            }
            long s = ((Number) seconds).longValue();
            if (s < CommandType.MIN_INTERVAL_SECONDS || s > CommandType.MAX_INTERVAL_SECONDS) {
                throw new ApiException(HttpStatus.BAD_REQUEST, rule);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("seconds", (int) s);
            return out;
        }
        if (!p.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, type + " takes no params");
        }
        return Map.of();
    }

    private CommandResponse toResponse(PumpCommand c) {
        Map<String, Object> params;
        try {
            params = json.readValue(c.getParams(), MAP);
        } catch (JsonProcessingException e) {
            params = Map.of();
        }
        return new CommandResponse(c.getId(), c.getType().name(), params, c.getStatus().name(),
                c.getCreatedAt(), c.getExpiresAt(), c.getSentAt(), c.getAckedAt(), c.getCompletedAt(), c.getResultMessage());
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise command", e);
        }
    }

    private PumpDevice owned(String userId, String deviceId) {
        return devices.findByDeviceIdAndOwnerUserId(deviceId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pump not found"));
    }
}
