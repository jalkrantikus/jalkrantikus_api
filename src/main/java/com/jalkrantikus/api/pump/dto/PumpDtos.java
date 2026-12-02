package com.jalkrantikus.api.pump.dto;

import java.time.Instant;
import java.util.List;

import com.jalkrantikus.api.pump.model.PumpDevice;
import com.jalkrantikus.api.pump.model.PumpTelemetry;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class PumpDtos {
    private PumpDtos() {}

    public static final String DEVICE_ID_REGEX = "^[A-Za-z0-9_-]{3,64}$";

    /**
     * JSON body a gateway publishes to pumps/{deviceId}/telemetry. The device id comes from the topic, never the body.
     * {@code ts} is optional (ISO-8601 UTC); power values are optional and stored as sent.
     */
    public record TelemetryMessage(
            Instant ts,
            @NotNull @DecimalMin("0") @DecimalMax("500") Double voltageR,
            @NotNull @DecimalMin("0") @DecimalMax("500") Double voltageY,
            @NotNull @DecimalMin("0") @DecimalMax("500") Double voltageB,
            @NotNull @DecimalMin("0") @DecimalMax("50") Double currentR,
            @NotNull @DecimalMin("0") @DecimalMax("50") Double currentY,
            @NotNull @DecimalMin("0") @DecimalMax("50") Double currentB,
            @NotNull @DecimalMin("0") @DecimalMax("60") Double frequency,
            @NotNull @Min(0) @Max(65535) Integer fault,
            @PositiveOrZero Double powerR,
            @PositiveOrZero Double powerY,
            @PositiveOrZero Double powerB,
            @PositiveOrZero Double powerTotal) {}

    public record RegisterPumpRequest(
            @NotBlank @Pattern(regexp = DEVICE_ID_REGEX, message = "Use 3-64 letters, digits, '-' or '_'") String deviceId,
            @Size(max = 100) String name) {}

    public record PumpResponse(String deviceId, String name, Instant createdAt, Instant lastSeenAt) {
        public static PumpResponse from(PumpDevice d) {
            return new PumpResponse(d.getDeviceId(), d.getName(), d.getCreatedAt(), d.getLastSeenAt());
        }
    }

    public record TelemetryResponse(Instant recordedAt, Instant receivedAt,
                                    double voltageR, double voltageY, double voltageB,
                                    double currentR, double currentY, double currentB,
                                    double frequency, int fault,
                                    Double powerR, Double powerY, Double powerB, Double powerTotal) {
        public static TelemetryResponse from(PumpTelemetry t) {
            return new TelemetryResponse(t.getRecordedAt(), t.getReceivedAt(),
                    t.getVoltageR(), t.getVoltageY(), t.getVoltageB(),
                    t.getCurrentR(), t.getCurrentY(), t.getCurrentB(),
                    t.getFrequency(), t.getFault(),
                    t.getPowerR(), t.getPowerY(), t.getPowerB(), t.getPowerTotal());
        }
    }

    public record PumpListResponse(boolean success, List<PumpResponse> pumps) {}
    public record PumpEnvelope(boolean success, String message, PumpResponse pump) {}
    public record LatestTelemetryResponse(boolean success, TelemetryResponse telemetry) {}
    public record TelemetryHistoryResponse(boolean success, Instant from, Instant to, List<TelemetryResponse> readings) {}
}
