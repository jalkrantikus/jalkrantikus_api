package com.jalkrantikus.api.security;
import static org.junit.jupiter.api.Assertions.*; import java.time.*; import com.jalkrantikus.api.config.JwtProperties; import org.junit.jupiter.api.Test;
class JwtServiceTest {
 private static final String SECRET="a-very-long-test-secret-that-is-at-least-thirty-two-bytes";
 @Test void generatesAndValidates(){JwtService jwt=new JwtService(new JwtProperties(SECRET,60000),Clock.systemUTC());assertEquals("user-1",jwt.userId(jwt.generate("user-1")));}
 @Test void rejectsInvalidAndExpired(){JwtService jwt=new JwtService(new JwtProperties(SECRET,1000),Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"),ZoneOffset.UTC));String token=jwt.generate("u");JwtService parser=new JwtService(new JwtProperties(SECRET,1000),Clock.systemUTC());assertThrows(Exception.class,()->parser.userId(token));assertThrows(Exception.class,()->parser.userId(token+"x"));}
}
