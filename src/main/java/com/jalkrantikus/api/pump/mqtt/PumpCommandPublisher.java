package com.jalkrantikus.api.pump.mqtt;

/** Sends a command message to one pump gateway. Implemented by {@link MqttGateway} when MQTT is enabled. */
public interface PumpCommandPublisher {
    /**
     * Publishes {@code payload} to pumps/{deviceId}/commands at QoS 1 and returns once the broker has accepted it.
     *
     * @throws CommandPublishException when the broker is unreachable or did not accept the message
     */
    void publishCommand(String deviceId, byte[] payload);

    class CommandPublishException extends RuntimeException {
        public CommandPublishException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
