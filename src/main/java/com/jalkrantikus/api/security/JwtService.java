package com.jalkrantikus.api.security;
import java.nio.charset.StandardCharsets; import java.time.Clock; import java.util.Date;
import javax.crypto.SecretKey;
import com.jalkrantikus.api.config.JwtProperties;
import io.jsonwebtoken.Claims; import io.jsonwebtoken.Jwts; import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
@Service public class JwtService {
 private final JwtProperties props; private final Clock clock; private final SecretKey key;
 public JwtService(JwtProperties props,Clock clock){this.props=props;this.clock=clock;this.key=Keys.hmacShaKeyFor(props.secret().getBytes(StandardCharsets.UTF_8));}
 public String generate(String userId){var now=clock.instant();return Jwts.builder().subject(userId).issuedAt(Date.from(now)).expiration(Date.from(now.plusMillis(props.expiration()))).signWith(key).compact();}
 public String userId(String token){Claims c=Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();return c.getSubject();}
}
