package com.jalkrantikus.api.pump.controller;

import java.time.Instant;

import com.jalkrantikus.api.pump.dto.PumpDtos.LatestTelemetryResponse;
import com.jalkrantikus.api.pump.dto.PumpDtos.PumpEnvelope;
import com.jalkrantikus.api.pump.dto.PumpDtos.PumpListResponse;
import com.jalkrantikus.api.pump.dto.PumpDtos.RegisterPumpRequest;
import com.jalkrantikus.api.pump.dto.PumpDtos.TelemetryHistoryResponse;
import com.jalkrantikus.api.pump.service.PumpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pumps")
@SecurityRequirement(name = "bearerAuth")
public class PumpController {
    private final PumpService pumps;

    public PumpController(PumpService pumps) {
        this.pumps = pumps;
    }

    @Operation(summary = "Register a pump gateway to the current user", responses = {
            @ApiResponse(responseCode = "201"), @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "409", description = "Device id already registered")})
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PumpEnvelope register(Authentication a, @Valid @RequestBody RegisterPumpRequest request) {
        return new PumpEnvelope(true, "Pump registered", pumps.register(a.getName(), request));
    }

    @Operation(summary = "List the current user's pumps")
    @GetMapping
    public PumpListResponse list(Authentication a) {
        return new PumpListResponse(true, pumps.list(a.getName()));
    }

    @Operation(summary = "Latest reading of one of the current user's pumps", responses = {
            @ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "404", description = "Pump not found or no readings yet")})
    @GetMapping("/{deviceId}/telemetry/latest")
    public LatestTelemetryResponse latest(Authentication a, @PathVariable String deviceId) {
        return new LatestTelemetryResponse(true, pumps.latest(a.getName(), deviceId));
    }

    @Operation(summary = "Readings of one of the current user's pumps, oldest first (default last 24h, max 7 days)", responses = {
            @ApiResponse(responseCode = "200"), @ApiResponse(responseCode = "400", description = "Invalid range"),
            @ApiResponse(responseCode = "404", description = "Pump not found")})
    @GetMapping("/{deviceId}/telemetry")
    public TelemetryHistoryResponse history(Authentication a, @PathVariable String deviceId,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        Instant[] range = pumps.range(from, to);
        return new TelemetryHistoryResponse(true, range[0], range[1], pumps.history(a.getName(), deviceId, range[0], range[1]));
    }
}
