package com.jalkrantikus.api.otp.service;

public interface OtpService {
    void sendOtp(String mobileNumber);

    void verifyOtp(String mobileNumber, String otp);
}
