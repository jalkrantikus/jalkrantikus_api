package com.jalkrantikus.api;

import com.jalkrantikus.api.config.JwtProperties;
import com.jalkrantikus.api.config.OtpProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({OtpProperties.class, JwtProperties.class})
public class JalkrantikusApiApplication {
    public static void main(String[] args) { SpringApplication.run(JalkrantikusApiApplication.class, args); }
}
