package com.jalkrantikus.api.auth.dto;

import com.jalkrantikus.api.user.dto.UserResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class AuthDtos {
    private AuthDtos() {}
    public record SendOtpRequest(@NotBlank(message="Mobile number is required") @Pattern(regexp="^(?:\\+91|91)?[6-9]\\d{9}$", message="Invalid Indian mobile number") String mobileNumber) {}
    public record VerifyOtpRequest(@NotBlank @Pattern(regexp="^(?:\\+91|91)?[6-9]\\d{9}$", message="Invalid Indian mobile number") String mobileNumber,
                                   @NotBlank @Pattern(regexp="^\\d{6}$", message="OTP must be exactly 6 digits") String otp) {}
    public record AuthResponse(boolean success, String message, boolean isNewUser, String accessToken, String tokenType, UserResponse user) {}
}
