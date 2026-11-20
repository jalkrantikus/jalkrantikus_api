package com.jalkrantikus.api.auth.controller;

import java.util.Map;

import com.jalkrantikus.api.auth.dto.AuthDtos.SendOtpRequest;
import com.jalkrantikus.api.auth.dto.AuthDtos.VerifyOtpRequest;
import com.jalkrantikus.api.auth.dto.AuthDtos.AuthResponse;
import com.jalkrantikus.api.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @Operation(summary = "Send a one-time password", responses = {@ApiResponse(responseCode = "200", description = "Accepted"), @ApiResponse(responseCode = "400", description = "Validation error"), @ApiResponse(responseCode = "429", description = "Resend too soon")})
    @PostMapping("/send-otp")
    public Map<String, Object> send(@Valid @RequestBody SendOtpRequest request) {
        auth.send(request.mobileNumber());
        return Map.of("success", true, "message", "OTP sent successfully");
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
