package com.jalkrantikus.api.otp.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import com.jalkrantikus.api.config.OtpProperties;
import com.jalkrantikus.api.exception.ApiException;
import com.jalkrantikus.api.otp.model.OtpVerification;
import com.jalkrantikus.api.otp.repository.OtpVerificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class DatabaseOtpService implements OtpService {
 private final OtpVerificationRepository repository; private final OtpProvider provider; private final PasswordEncoder encoder; private final OtpProperties properties; private final Clock clock; private final SecureRandom random=new SecureRandom();
 public DatabaseOtpService(OtpVerificationRepository r,OtpProvider p,PasswordEncoder e,OtpProperties props,Clock clock){repository=r;provider=p;encoder=e;properties=props;this.clock=clock;}
 @Override public synchronized String sendOtp(String mobile){
   Instant now=clock.instant(); repository.findFirstByMobileNumberAndVerifiedFalseOrderByCreatedAtDesc(mobile).ifPresent(old->{
     if(old.getCreatedAt().plusSeconds(properties.resendIntervalSeconds()).isAfter(now)) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Please wait before requesting another OTP");
     old.setVerified(true); repository.save(old);
   });
   int bound=(int)Math.pow(10,properties.length()); String otp=String.format("%0"+properties.length()+"d",random.nextInt(bound));
   OtpVerification item=new OtpVerification(); item.setMobileNumber(mobile);item.setOtpHash(encoder.encode(otp));item.setCreatedAt(now);item.setExpiresAt(now.plus(Duration.ofMinutes(properties.expiryMinutes())));
   item=repository.save(item);
   try{provider.send(mobile,otp);}catch(RuntimeException e){repository.delete(item);throw e;}
   return otp;
 }
 @Override public synchronized void verifyOtp(String mobile,String otp){
   OtpVerification item=repository.findFirstByMobileNumberAndVerifiedFalseOrderByCreatedAtDesc(mobile).orElseThrow(()->new ApiException(HttpStatus.BAD_REQUEST,"Invalid OTP"));
   if(!item.getExpiresAt().isAfter(clock.instant())){item.setVerified(true);repository.save(item);throw new ApiException(HttpStatus.BAD_REQUEST,"OTP has expired");}
   if(item.getAttempts()>=properties.maxAttempts()){item.setVerified(true);repository.save(item);throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Maximum OTP attempts exceeded");}
   if(!encoder.matches(otp,item.getOtpHash())){item.setAttempts(item.getAttempts()+1);if(item.getAttempts()>=properties.maxAttempts()){item.setVerified(true);repository.save(item);throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Maximum OTP attempts exceeded");}repository.save(item);throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid OTP");}
   item.setVerified(true);repository.save(item);
 }
}
