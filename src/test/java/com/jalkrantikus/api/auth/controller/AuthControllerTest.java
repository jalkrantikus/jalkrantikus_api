package com.jalkrantikus.api.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jalkrantikus.api.auth.dto.AuthDtos.SendOtpRequest;
import com.jalkrantikus.api.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AuthControllerTest {
    private final AuthService auth = mock(AuthService.class);

    private AuthController controller(String otpDelivery) {
        MockEnvironment env = new MockEnvironment();
        if (otpDelivery != null) env.setProperty("otp.delivery", otpDelivery);
        return new AuthController(auth, env);
    }

    @Test
    void logDeliveryReturnsOtpInResponse() {
        when(auth.send("9876543210")).thenReturn("123456");
        var body = controller("log").send(new SendOtpRequest("9876543210"));
        assertEquals("123456", body.get("devOtp"));
        assertEquals(true, body.get("success"));
    }

    @Test
    void smsDeliveryNeverReturnsOtp() {
        when(auth.send("9876543210")).thenReturn("123456");
        assertFalse(controller(null).send(new SendOtpRequest("9876543210")).containsKey("devOtp"));
        assertFalse(controller("sms").send(new SendOtpRequest("9876543210")).containsKey("devOtp"));
    }
}
