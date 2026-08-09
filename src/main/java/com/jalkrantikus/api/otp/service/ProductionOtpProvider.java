package com.jalkrantikus.api.otp.service;
import com.jalkrantikus.api.exception.ApiException;
import org.springframework.context.annotation.Profile; import org.springframework.http.HttpStatus; import org.springframework.stereotype.Component;
@Component @Profile("!dev")
public class ProductionOtpProvider implements OtpProvider {
 public void send(String mobileNumber,String otp){throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"OTP delivery provider is not configured");}
}
