package com.jalkrantikus.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@ConfigurationProperties(prefix = "otp")
public record OtpProperties(@Min(4) @Max(8) int length, @Min(1) long expiryMinutes,
                            @Min(1) int maxAttempts, @Min(1) long resendIntervalSeconds) {}
