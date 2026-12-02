package com.jalkrantikus.api.auth.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import com.jalkrantikus.api.auth.dto.AuthDtos.SendOtpRequest;
import com.jalkrantikus.api.auth.dto.AuthDtos.VerifyOtpRequest;
import com.jalkrantikus.api.auth.dto.AuthDtos.AuthResponse;
import com.jalkrantikus.api.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final boolean devMode;

    public AuthController(AuthService auth, Environment environment) {
        this.auth = auth;
        this.devMode = "log".equals(environment.getProperty("otp.delivery", "sms"));
    }

    @Operation(summary = "Send a one-time password", description = "With OTP delivery set to log (local profile) no SMS is sent; the code is returned as devOtp and written to the log.", responses = {@ApiResponse(responseCode = "200", description = "Accepted"), @ApiResponse(responseCode = "400", description = "Validation error"), @ApiResponse(responseCode = "429", description = "Resend too soon")})
    @PostMapping("/send-otp")
    public Map<String, Object> send(@Valid @RequestBody SendOtpRequest request) {
        String code = auth.send(request.mobileNumber());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("message", "OTP sent successfully");
        if (devMode) {
            // Log delivery (local only, refused in prod): there is no SMS, so hand the code back for testing.
            body.put("devOtp", code);
        }
        return body;
    }

    @Operation(summary = "Verify OTP and log in", responses = {@ApiResponse(responseCode = "200", description = "JWT issued"), @ApiResponse(responseCode = "400", description = "Invalid or expired OTP"), @ApiResponse(responseCode = "429", description = "Attempts exceeded")})
    @PostMapping("/verify-otp")
    public AuthResponse verify(@Valid @RequestBody VerifyOtpRequest request) {
        return auth.verify(request.mobileNumber(), request.otp());
    }

    @Operation(summary = "Stateless logout (client must delete token)")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
