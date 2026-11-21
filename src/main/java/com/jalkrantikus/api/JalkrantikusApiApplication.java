package com.jalkrantikus.api;

import com.jalkrantikus.api.config.JwtProperties;
import com.jalkrantikus.api.config.MqttProperties;
import com.jalkrantikus.api.config.OtpProperties;
import com.jalkrantikus.api.config.TwoFactorProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({OtpProperties.class, JwtProperties.class, TwoFactorProperties.class, MqttProperties.class})
public class JalkrantikusApiApplication {
    public static void main(String[] args) { SpringApplication.run(JalkrantikusApiApplication.class, args); }
}
