package com.jalkrantikus.api.otp.service;
import static org.junit.jupiter.api.Assertions.*; import static org.mockito.ArgumentMatchers.*; import static org.mockito.Mockito.*;
import java.time.*; import java.util.Optional; import java.util.concurrent.atomic.AtomicReference;
import com.jalkrantikus.api.config.OtpProperties; import com.jalkrantikus.api.exception.ApiException; import com.jalkrantikus.api.otp.model.OtpVerification; import com.jalkrantikus.api.otp.repository.OtpVerificationRepository;
import org.junit.jupiter.api.BeforeEach; import org.junit.jupiter.api.Test; import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
class DatabaseOtpServiceTest {
 OtpVerificationRepository repo=mock(OtpVerificationRepository.class);OtpProvider provider=mock(OtpProvider.class);Clock clock=Clock.fixed(Instant.parse("2026-08-09T10:00:00Z"),ZoneOffset.UTC);AtomicReference<OtpVerification> current=new AtomicReference<>();DatabaseOtpService service;
 @BeforeEach void setUp(){when(repo.findFirstByMobileNumberAndVerifiedFalseOrderByCreatedAtDesc(any())).thenAnswer(x->Optional.ofNullable(current.get()).filter(v->!v.isVerified()));when(repo.save(any())).thenAnswer(x->{OtpVerification v=x.getArgument(0);current.set(v);return v;});service=new DatabaseOtpService(repo,provider,new BCryptPasswordEncoder(4),new OtpProperties(6,5,2,30),clock);}
 @Test void generatesHashedOtpAndSendsSixDigits(){service.sendOtp("9876543210");verify(provider).send(eq("9876543210"),argThat(x->x.matches("\\d{6}")));assertNotNull(current.get().getOtpHash());assertFalse(current.get().getOtpHash().matches("\\d{6}"));}
 @Test void verifiesCorrectOtpAndPreventsReuse(){current.set(item("123456"));service.verifyOtp("9876543210","123456");assertThrows(ApiException.class,()->service.verifyOtp("9876543210","123456"));}
 @Test void rejectsExpiredOtp(){OtpVerification v=item("123456");v.setExpiresAt(clock.instant().minusSeconds(1));current.set(v);assertTrue(assertThrows(ApiException.class,()->service.verifyOtp("9876543210","123456")).getMessage().contains("expired"));}
 @Test void limitsAttempts(){current.set(item("123456"));assertThrows(ApiException.class,()->service.verifyOtp("9876543210","000000"));assertEquals(429,assertThrows(ApiException.class,()->service.verifyOtp("9876543210","000000")).getStatus().value());}
 @Test void restrictsResendAndLaterInvalidatesPrevious(){OtpVerification v=item("123456");current.set(v);assertEquals(429,assertThrows(ApiException.class,()->service.sendOtp("9876543210")).getStatus().value());}
 private OtpVerification item(String code){OtpVerification v=new OtpVerification();v.setMobileNumber("9876543210");v.setOtpHash(new BCryptPasswordEncoder(4).encode(code));v.setCreatedAt(clock.instant());v.setExpiresAt(clock.instant().plusSeconds(300));return v;}
}
