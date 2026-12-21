package com.jalkrantikus.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Connection to the MQTT broker that pump gateways publish telemetry to.
 *
 * @param enabled   connect to the broker on startup; when false the API runs without MQTT
 * @param brokerUrl e.g. tcp://localhost:1883, or ssl://broker.example.com:8883 for TLS
 * @param clientId  MQTT client id of this API instance; must be unique per running instance
 * @param username  the API's own broker user (blank for none)
 * @param password  the API's own broker password
 * @param topic     telemetry topic filter to subscribe to; may be a shared subscription such as $share/api/pumps/+/telemetry
 * @param ackTopic  command-acknowledgement topic filter to subscribe to (pumps/+/acks); blank to not receive acks
 * @param qos       subscription QoS (1 = at least once, recommended)
 */
@Validated
@ConfigurationProperties(prefix = "mqtt")
public record MqttProperties(boolean enabled, String brokerUrl, String clientId, String username,
                             String password, String topic, String ackTopic, @Min(0) @Max(2) int qos) {
}
