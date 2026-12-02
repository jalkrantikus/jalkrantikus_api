package com.jalkrantikus.api.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class StartupProfileCheckTest {
    @Test
    void acceptsEachEnvironmentWithValidDelivery() {
        assertDoesNotThrow(() -> StartupProfileCheck.check(List.of("local"), "log"));
        assertDoesNotThrow(() -> StartupProfileCheck.check(List.of("dev"), "sms"));
        assertDoesNotThrow(() -> StartupProfileCheck.check(List.of("prod"), "sms"));
    }

    @Test
    void requiresExactlyOneEnvironment() {
        assertThrows(IllegalStateException.class, () -> StartupProfileCheck.check(List.of(), "sms"));
        assertThrows(IllegalStateException.class, () -> StartupProfileCheck.check(List.of("local", "prod"), "sms"));
        assertThrows(IllegalStateException.class, () -> StartupProfileCheck.check(List.of("staging"), "sms"));
    }

    @Test
    void refusesUnknownDeliveryAndLogDeliveryInProd() {
        assertThrows(IllegalStateException.class, () -> StartupProfileCheck.check(List.of("local"), "email"));
        assertThrows(IllegalStateException.class, () -> StartupProfileCheck.check(List.of("prod"), "log"));
    }

    private static MockEnvironment prod() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("otp.delivery", "sms");
        env.setProperty("mqtt.enabled", "true");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/jalkranti");
        env.setProperty("spring.datasource.username", "jalkranti");
        env.setProperty("spring.datasource.password", "x");
        env.setProperty("jwt.secret", "x");
        env.setProperty("two-factor.api-key", "x");
        env.setProperty("mqtt.password", "x");
        return env;
    }

    @Test
    void prodStartsWhenEverythingIsSet() {
        assertDoesNotThrow(() -> new StartupProfileCheck().postProcessEnvironment(prod(), null));
    }

    @Test
    void prodNamesEveryMissingVariable() {
        MockEnvironment env = prod();
        env.setProperty("spring.datasource.url", "${DB_URL}");
        env.setProperty("jwt.secret", "");
        env.setProperty("mqtt.password", "${MQTT_PASSWORD}");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new StartupProfileCheck().postProcessEnvironment(env, null));
        assertEquals("The prod profile needs these environment variables: DB_URL, JWT_SECRET, MQTT_PASSWORD", e.getMessage());
    }

    @Test
    void prodWithoutMqttDoesNotNeedBrokerPassword() {
        MockEnvironment env = prod();
        env.setProperty("mqtt.enabled", "false");
        env.setProperty("mqtt.password", "${MQTT_PASSWORD}");
        assertDoesNotThrow(() -> new StartupProfileCheck().postProcessEnvironment(env, null));
    }
}
