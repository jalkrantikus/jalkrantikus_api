package com.jalkrantikus.api.pump.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;

public final class CommandDtos {
    private CommandDtos() {}

    /** Body of POST /api/pumps/{deviceId}/commands, e.g. {"type":"SET_INTERVAL","params":{"seconds":60}}. */
    public record SendCommandRequest(@NotBlank String type, Map<String, Object> params) {}

    /** The command as stored, with what the gateway reported back. */
    public record CommandResponse(String commandId, String type, Map<String, Object> params, String status,
                                  Instant createdAt, Instant expiresAt, Instant sentAt, Instant ackedAt,
                                  Instant completedAt, String resultMessage) {}

    public record CommandEnvelope(boolean success, String message, CommandResponse command) {}
    public record CommandListResponse(boolean success, List<CommandResponse> commands) {}

    /** JSON published to pumps/{deviceId}/commands. {@code params} is always an object, empty when unused. */
    public record CommandMessage(String commandId, String type, Map<String, Object> params,
                                 Instant issuedAt, Instant expiresAt) {}

    /**
     * JSON a gateway publishes to pumps/{deviceId}/acks: {"commandId":"...","status":"received|done|failed","message":"..."}.
     * The device id comes from the topic, never the body. A longer message is cut to 500 characters.
     */
    public record CommandAck(String commandId, String status, String message) {}
}
