package com.jalkrantikus.api.pump.mqtt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jalkrantikus.api.config.MqttProperties;
import com.jalkrantikus.api.pump.service.TelemetryIngestionService;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.junit.jupiter.api.Test;

class MqttTelemetrySubscriberTest {
    private final TelemetryIngestionService ingestion = mock(TelemetryIngestionService.class);
    private final MqttTelemetrySubscriber subscriber = new MqttTelemetrySubscriber(
            new MqttProperties(true, "tcp://localhost:1883", "test", null, null, "pumps/+/telemetry", 1), ingestion);

    @Test
    void topicPatternAcceptsOnlyTelemetryTopics() {
        assertTrue(MqttTelemetrySubscriber.TELEMETRY_TOPIC.matcher("pumps/PUMP-001/telemetry").matches());
        assertFalse(MqttTelemetrySubscriber.TELEMETRY_TOPIC.matcher("pumps/PUMP-001/commands").matches());
        assertFalse(MqttTelemetrySubscriber.TELEMETRY_TOPIC.matcher("pumps/a/b/telemetry").matches());
        assertFalse(MqttTelemetrySubscriber.TELEMETRY_TOPIC.matcher("pumps/ab/telemetry").matches());
    }

    @Test
    void passesDeviceIdFromTopic() {
        MqttMessage message = new MqttMessage("{}".getBytes());
        subscriber.messageArrived("pumps/PUMP-001/telemetry", message);
        verify(ingestion).ingest(eq("PUMP-001"), any());
        subscriber.messageArrived("other/topic", message);
        verify(ingestion, never()).ingest(eq("topic"), any());
    }

    @Test
    void neverThrowsFromCallback() {
        when(ingestion.ingest(any(), any())).thenThrow(new IllegalStateException("database down"));
        assertDoesNotThrow(() -> subscriber.messageArrived("pumps/PUMP-001/telemetry", new MqttMessage("{}".getBytes())));
    }
}
