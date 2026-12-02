package com.jalkrantikus.api.otp.service;

import java.util.Map;

import com.jalkrantikus.api.config.TwoFactorProperties;
import com.jalkrantikus.api.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Delivers OTPs by SMS through 2Factor.in using a custom OTP value and an approved template:
 * {@code GET {baseUrl}/API/V1/{apiKey}/SMS/{phone}/{otp}/{templateName}}.
 */
@Component
@ConditionalOnProperty(name = "otp.delivery", havingValue = "sms", matchIfMissing = true)
public class ProductionOtpProvider implements OtpProvider {
    private static final Logger log = LoggerFactory.getLogger(ProductionOtpProvider.class);
    private static final String SEND_PATH = "/API/V1/{apiKey}/SMS/{phone}/{otp}/{template}";

    private final TwoFactorProperties properties;
    private final RestClient client;

    public ProductionOtpProvider(TwoFactorProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.client = builder.baseUrl(StringUtils.hasText(properties.baseUrl()) ? properties.baseUrl() : "https://2factor.in").build();
    }

    @Override
    public void send(String mobileNumber, String otp) {
        if (!StringUtils.hasText(properties.apiKey()) || !StringUtils.hasText(properties.templateName())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "OTP delivery provider is not configured");
        }
        Map<?, ?> body;
        try {
            body = client.get()
                    .uri(SEND_PATH, properties.apiKey(), "91" + mobileNumber, otp, properties.templateName())
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientException e) {
            log.error("2Factor OTP request failed for mobile ending {}: {}", tail(mobileNumber), e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to send OTP, please try again later");
        }
        if (body == null || !"Success".equalsIgnoreCase(String.valueOf(body.get("Status")))) {
            log.error("2Factor rejected OTP for mobile ending {}: {}", tail(mobileNumber), body == null ? "empty response" : body.get("Details"));
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to send OTP, please try again later");
        }
        log.info("OTP sent via 2Factor to mobile ending {}", tail(mobileNumber));
    }

    private static String tail(String mobileNumber) {
        return mobileNumber.length() > 4 ? mobileNumber.substring(mobileNumber.length() - 4) : "****";
    }
}
