package com.jalkrantikus.api.otp.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jalkrantikus.api.config.TwoFactorProperties;
import com.jalkrantikus.api.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;

class TwoFactorOtpProviderTest {
    @Test
    void sendsApplicationGeneratedOtpUsingFreeCreditApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://2factor.in/API/V1/test-key/SMS/9876543210/123456"))
                .andRespond(withSuccess("{\"Status\":\"Success\",\"Details\":\"session-id\"}", MediaType.APPLICATION_JSON));

        TwoFactorOtpProvider provider = new TwoFactorOtpProvider(builder, properties("test-key", ""));

        assertDoesNotThrow(() -> provider.send("9876543210", "123456"));
        server.verify();
    }

    @Test
    void includesConfiguredTemplateName() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://2factor.in/API/V1/test-key/SMS/9876543210/123456/JALKRANTIKUS"))
                .andRespond(withSuccess("{\"Status\":\"Success\"}", MediaType.APPLICATION_JSON));

        new TwoFactorOtpProvider(builder, properties("test-key", "JALKRANTIKUS"))
                .send("9876543210", "123456");

        server.verify();
    }

    @Test
    void rejectsMissingCredentialsWithoutMakingARequest() {
        TwoFactorOtpProvider provider = new TwoFactorOtpProvider(RestClient.builder(), properties("", ""));

        ApiException exception = assertThrows(ApiException.class,
                () -> provider.send("9876543210", "123456"));

        assertEquals(503, exception.getStatus().value());
    }

    @Test
    void mapsProviderFailureToServiceUnavailable() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://2factor.in/API/V1/test-key/SMS/9876543210/123456"))
                .andRespond(withSuccess("{\"Status\":\"Error\",\"Details\":\"Insufficient Credits\"}", MediaType.APPLICATION_JSON));

        ApiException exception = assertThrows(ApiException.class,
                () -> new TwoFactorOtpProvider(builder, properties("test-key", ""))
                        .send("9876543210", "123456"));

        assertEquals(503, exception.getStatus().value());
        server.verify();
    }

    private TwoFactorProperties properties(String apiKey, String template) {
        return new TwoFactorProperties(apiKey, "https://2factor.in", template);
    }
}
