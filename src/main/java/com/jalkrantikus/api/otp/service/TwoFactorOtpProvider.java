package com.jalkrantikus.api.otp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.jalkrantikus.api.config.TwoFactorProperties;
import com.jalkrantikus.api.exception.ApiException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@Profile("!dev")
public class TwoFactorOtpProvider implements OtpProvider {
    private final RestClient client;
    private final TwoFactorProperties properties;

    public TwoFactorOtpProvider(RestClient.Builder builder, TwoFactorProperties properties) {
        this.client = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    @Override
    public void send(String mobileNumber, String otp) {
        if (!StringUtils.hasText(properties.apiKey())) {
            throw unavailable();
        }

        try {
            JsonNode response = client.get()
                    .uri(uriBuilder -> {
                        var path = uriBuilder.pathSegment("API", "V1", properties.apiKey(), "SMS", mobileNumber, otp);
                        if (StringUtils.hasText(properties.templateName())) {
                            path.pathSegment(properties.templateName());
                        }
                        return path.build();
                    })
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || !"Success".equalsIgnoreCase(response.path("Status").asText())) {
                throw unavailable();
            }
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "OTP delivery service is unavailable");
    }
}
