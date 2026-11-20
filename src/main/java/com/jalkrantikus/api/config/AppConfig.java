package com.jalkrantikus.api.config;
import java.time.Clock;
import org.springframework.context.annotation.Bean; import org.springframework.context.annotation.Configuration; import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; import org.springframework.security.crypto.password.PasswordEncoder;
@Configuration @EnableScheduling public class AppConfig {
 @Bean Clock clock(){return Clock.systemUTC();}
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}
}
