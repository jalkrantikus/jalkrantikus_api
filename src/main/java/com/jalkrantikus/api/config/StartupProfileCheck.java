package com.jalkrantikus.api.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/**
 * Stops startup before anything connects when the environment is ambiguous or unsafe:
 * exactly one of the local, dev or prod profiles must be active, otp.delivery must be "sms" or "log",
 * prod must never use "log" (it would hand out OTPs in API responses), and prod must have its
 * database, JWT, SMS and broker credentials set, reported by variable name.
 * Registered in META-INF/spring.factories so it runs right after the configuration files are loaded.
 */
public class StartupProfileCheck implements EnvironmentPostProcessor {
    static final Set<String> ENVIRONMENTS = Set.of("local", "dev", "prod");

    /** Settings prod must get from its environment, with the variable that supplies each. */
    static final Map<String, String> PROD_REQUIRED = new LinkedHashMap<>();
    static {
        PROD_REQUIRED.put("spring.datasource.url", "DB_URL");
        PROD_REQUIRED.put("spring.datasource.username", "DB_USERNAME");
        PROD_REQUIRED.put("spring.datasource.password", "DB_PASSWORD");
        PROD_REQUIRED.put("jwt.secret", "JWT_SECRET");
        PROD_REQUIRED.put("two-factor.api-key", "TWO_FACTOR_API_KEY");
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> active = Arrays.asList(environment.getActiveProfiles());
        check(active, environment.getProperty("otp.delivery", "sms"));
        if (active.contains("prod")) {
            Map<String, String> required = new LinkedHashMap<>(PROD_REQUIRED);
            if (Boolean.parseBoolean(value(environment, "mqtt.enabled"))) {
                required.put("mqtt.password", "MQTT_PASSWORD");
            }
            List<String> missing = new ArrayList<>();
            required.forEach((property, variable) -> {
                if (!StringUtils.hasText(value(environment, property))) missing.add(variable);
            });
            if (!missing.isEmpty()) {
                throw new IllegalStateException("The prod profile needs these environment variables: " + String.join(", ", missing));
            }
        }
    }

    /** The resolved value, or null when it is unset or refers to a variable that isn't set. */
    private static String value(ConfigurableEnvironment environment, String property) {
        try {
            return environment.getProperty(property);
        } catch (IllegalArgumentException unresolvedPlaceholder) {
            return null;
        }
    }

    static void check(List<String> activeProfiles, String otpDelivery) {
        List<String> chosen = activeProfiles.stream().filter(ENVIRONMENTS::contains).toList();
        if (chosen.size() != 1) {
            throw new IllegalStateException("Set exactly one environment profile with spring.profiles.active "
                    + "(or SPRING_PROFILES_ACTIVE): local, dev or prod. Active profiles: " + activeProfiles);
        }
        if (!"sms".equals(otpDelivery) && !"log".equals(otpDelivery)) {
            throw new IllegalStateException("otp.delivery (OTP_DELIVERY) must be 'sms' or 'log', not '" + otpDelivery + "'");
        }
        if ("prod".equals(chosen.get(0)) && !"sms".equals(otpDelivery)) {
            throw new IllegalStateException("The prod profile must send OTPs by SMS; remove OTP_DELIVERY=" + otpDelivery);
        }
    }
}
