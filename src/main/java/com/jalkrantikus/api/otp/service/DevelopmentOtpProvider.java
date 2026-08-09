package com.jalkrantikus.api.otp.service;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile; import org.springframework.stereotype.Component;
@Component @Profile("dev")
public class DevelopmentOtpProvider implements OtpProvider {
 private static final Logger log=LoggerFactory.getLogger(DevelopmentOtpProvider.class);
 public void send(String mobileNumber,String otp){log.info("Development OTP for mobile ending {} is {}",mobileNumber.substring(6),otp);}
}
