package com.jalkrantikus.api.otp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jalkrantikus.api.config.TwoFactorProperties;
import com.jalkrantikus.api.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProductionOtpProviderTest {
    private static final String URL = "https://2factor.test/API/V1/key-123/SMS/919876543210/123456/TEMPLATE";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private ProductionOtpProvider provider(String apiKey) {
        return new ProductionOtpProvider(new TwoFactorProperties(apiKey, "https://2factor.test", "TEMPLATE"), builder);
    }

    @Test
    void sendsOtpThroughTwoFactorTemplateEndpoint() {
        ProductionOtpProvider provider = provider("key-123");
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"Status\":\"Success\",\"Details\":\"session-id\"}", MediaType.APPLICATION_JSON));
        provider.send("9876543210", "123456");
        server.verify();
    }

    @Test
    void failsWhenGatewayReportsError() {
        ProductionOtpProvider provider = provider("key-123");
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"Status\":\"Error\",\"Details\":\"Invalid API Key\"}", MediaType.APPLICATION_JSON));
        assertEquals(503, assertThrows(ApiException.class, () -> provider.send("9876543210", "123456")).getStatus().value());
    }

    @Test
    void failsWhenGatewayIsUnavailable() {
        ProductionOtpProvider provider = provider("key-123");
        server.expect(requestTo(URL)).andRespond(withServerError());
        assertEquals(503, assertThrows(ApiException.class, () -> provider.send("9876543210", "123456")).getStatus().value());
    }

    @Test
    void failsFastWhenNotConfigured() {
        ProductionOtpProvider provider = provider("");
        assertEquals(503, assertThrows(ApiException.class, () -> provider.send("9876543210", "123456")).getStatus().value());
        server.verify();
    }
}
