package com.jalkrantikus.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the 2Factor.in SMS OTP gateway.
 *
 * @param apiKey       2Factor account API key
 * @param baseUrl      API base URL, e.g. https://2factor.in
 * @param templateName approved DLT SMS template name used to deliver the OTP
 */
@ConfigurationProperties(prefix = "two-factor")
public record TwoFactorProperties(String apiKey, String baseUrl, String templateName) {
}
