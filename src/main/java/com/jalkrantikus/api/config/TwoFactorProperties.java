package com.jalkrantikus.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "two-factor")
public record TwoFactorProperties(String apiKey, String baseUrl, String templateName) {
}
