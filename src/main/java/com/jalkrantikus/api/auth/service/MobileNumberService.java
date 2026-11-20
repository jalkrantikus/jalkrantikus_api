package com.jalkrantikus.api.auth.service;

import com.jalkrantikus.api.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MobileNumberService {
    public String normalize(String raw) {
        String value = raw == null ? "" : raw.replaceAll("[\\s()-]", "");
        if (value.startsWith("+91")) value = value.substring(3);
        else if (value.startsWith("91") && value.length() == 12) value = value.substring(2);
        if (!value.matches("[6-9]\\d{9}")) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid mobile number");
        return value;
    }
}
