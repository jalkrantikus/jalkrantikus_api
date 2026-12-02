package com.jalkrantikus.api.otp.service;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty; import org.springframework.stereotype.Component;
/** otp.delivery=log (local profile): no SMS; the code is logged and returned to the caller as devOtp. */
@Component @ConditionalOnProperty(name="otp.delivery", havingValue="log")
public class DevelopmentOtpProvider implements OtpProvider {
 private static final Logger log=LoggerFactory.getLogger(DevelopmentOtpProvider.class);
 public void send(String mobileNumber,String otp){log.info("Development OTP for mobile ending {} is {}",mobileNumber.substring(6),otp);}
}
