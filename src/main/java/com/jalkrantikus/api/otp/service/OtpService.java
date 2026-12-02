package com.jalkrantikus.api.otp.service;

public interface OtpService {
    /** Generates, stores and delivers a new OTP; returns the plain code so dev mode can show it. */
    String sendOtp(String mobileNumber);

    void verifyOtp(String mobileNumber, String otp);
}
