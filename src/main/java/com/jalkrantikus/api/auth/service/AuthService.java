package com.jalkrantikus.api.auth.service;

import java.time.Clock;

import com.jalkrantikus.api.auth.dto.AuthDtos.AuthResponse;
import com.jalkrantikus.api.otp.service.OtpService;
import com.jalkrantikus.api.security.JwtService;
import com.jalkrantikus.api.user.dto.UserResponse;
import com.jalkrantikus.api.user.model.User;
import com.jalkrantikus.api.user.repository.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final OtpService otp;
    private final MobileNumberService mobile;
    private final UserRepository users;
    private final JwtService jwt;
    private final Clock clock;

    public AuthService(OtpService o, MobileNumberService m, UserRepository u, JwtService j, Clock c) {
        otp = o;
        mobile = m;
        users = u;
        jwt = j;
        clock = c;
    }

    /** Returns the generated code; callers may expose it only when OTP delivery is "log". */
    public String send(String input) {
        return otp.sendOtp(mobile.normalize(input));
    }

    public AuthResponse verify(String input, String code) {
        String number = mobile.normalize(input);
        otp.verifyOtp(number, code);
        var found = users.findByMobileNumber(number);
        boolean fresh = found.isEmpty();
        User user = found.orElseGet(() -> {
            User u = new User();
            u.setMobileNumber(number);
            u.setCreatedAt(clock.instant());
            u.setActive(true);
            return u;
        });
        user.setLastLoginAt(clock.instant());
        user.setUpdatedAt(clock.instant());
        user = users.save(user);
        return new AuthResponse(true, "Login successful", fresh, jwt.generate(user.getId()), "Bearer", UserResponse.from(user));
    }
}
