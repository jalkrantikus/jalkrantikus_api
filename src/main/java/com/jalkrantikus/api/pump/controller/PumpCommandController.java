package com.jalkrantikus.api.pump.controller;

import com.jalkrantikus.api.pump.dto.CommandDtos.CommandEnvelope;
import com.jalkrantikus.api.pump.dto.CommandDtos.CommandListResponse;
import com.jalkrantikus.api.pump.dto.CommandDtos.SendCommandRequest;
import com.jalkrantikus.api.pump.service.PumpCommandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pumps/{deviceId}/commands")
@SecurityRequirement(name = "bearerAuth")
public class PumpCommandController {
    private final PumpCommandService commands;

    public PumpCommandController(PumpCommandService commands) {
        this.commands = commands;
    }

    @Operation(summary = "Send a command to one of the current user's pumps",
            description = "Types: START, STOP, RESET_FAULT, REQUEST_READING (valid 2 minutes, no params) and "
                    + "SET_INTERVAL (valid 24 hours, params {\"seconds\": 10-3600}). Returns once the message broker has "
                    + "the command; poll the command's status for the pump's answer.",
            responses = {
                    @ApiResponse(responseCode = "202", description = "Sent to the broker; status SENT"),
                    @ApiResponse(responseCode = "400", description = "Unknown type or invalid params"),
                    @ApiResponse(responseCode = "404", description = "Pump not found"),
                    @ApiResponse(responseCode = "409", description = "Pump is inactive"),
                    @ApiResponse(responseCode = "429", description = "More than 5 commands for this pump in a minute"),
                    @ApiResponse(responseCode = "503", description = "Message broker unreachable; the command is marked FAILED")})
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CommandEnvelope send(Authentication a, @PathVariable String deviceId, @Valid @RequestBody SendCommandRequest request) {
        return new CommandEnvelope(true, "Command sent", commands.send(a.getName(), deviceId, request));
    }

    @Operation(summary = "Status of one command",
            description = "PENDING, SENT, ACKNOWLEDGED (pump has it), DONE, FAILED or EXPIRED (no answer in time).",
            responses = {@ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "404", description = "Pump or command not found")})
    @GetMapping("/{commandId}")
    public CommandEnvelope status(Authentication a, @PathVariable String deviceId, @PathVariable String commandId) {
        return new CommandEnvelope(true, null, commands.status(a.getName(), deviceId, commandId));
    }

    @Operation(summary = "The pump's 50 most recent commands, newest first")
    @GetMapping
    public CommandListResponse recent(Authentication a, @PathVariable String deviceId) {
        return new CommandListResponse(true, commands.recent(a.getName(), deviceId));
    }
}
