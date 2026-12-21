package com.jalkrantikus.api.pump.mqtt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jalkrantikus.api.config.MqttProperties;
import com.jalkrantikus.api.pump.mqtt.PumpCommandPublisher.CommandPublishException;
import com.jalkrantikus.api.pump.service.CommandAckService;
import com.jalkrantikus.api.pump.service.TelemetryIngestionService;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.junit.jupiter.api.Test;

class MqttGatewayTest {
    private final TelemetryIngestionService ingestion = mock(TelemetryIngestionService.class);
    private final CommandAckService acks = mock(CommandAckService.class);
    private final MqttGateway gateway = new MqttGateway(
            new MqttProperties(true, "tcp://localhost:1883", "test", null, null, "pumps/+/telemetry", "pumps/+/acks", 1),
            ingestion, acks);

    @Test
    void topicPatternsAcceptOnlyTheirOwnTopics() {
        assertTrue(MqttGateway.TELEMETRY_TOPIC.matcher("pumps/PUMP-001/telemetry").matches());
        assertFalse(MqttGateway.TELEMETRY_TOPIC.matcher("pumps/PUMP-001/commands").matches());
        assertFalse(MqttGateway.TELEMETRY_TOPIC.matcher("pumps/a/b/telemetry").matches());
        assertFalse(MqttGateway.TELEMETRY_TOPIC.matcher("pumps/ab/telemetry").matches());
        assertFalse(MqttGateway.TELEMETRY_TOPIC.matcher("pumps/PUMP-001/telemetry ").matches());
        assertTrue(MqttGateway.ACK_TOPIC.matcher("pumps/PUMP-001/acks").matches());
        assertFalse(MqttGateway.ACK_TOPIC.matcher("pumps/PUMP-001/commands").matches());
        assertEquals("pumps/PUMP-001/commands", MqttGateway.commandTopic("PUMP-001"));
    }

    @Test
    void routesByTopicWithDeviceIdFromTopic() {
        MqttMessage message = new MqttMessage("{}".getBytes());
        gateway.messageArrived("pumps/PUMP-001/telemetry", message);
        verify(ingestion).ingest(eq("PUMP-001"), any());
        verify(acks, never()).handle(anyString(), any());

        gateway.messageArrived("pumps/PUMP-002/acks", message);
        verify(acks).handle(eq("PUMP-002"), any());

        gateway.messageArrived("pumps/PUMP-003/commands", message);
        gateway.messageArrived("other/topic", message);
        verify(ingestion, never()).ingest(eq("PUMP-003"), any());
        verify(acks, never()).handle(eq("PUMP-003"), any());
    }

    @Test
    void neverThrowsFromCallback() {
        when(ingestion.ingest(any(), any())).thenThrow(new IllegalStateException("database down"));
        when(acks.handle(any(), any())).thenThrow(new IllegalStateException("database down"));
        assertDoesNotThrow(() -> gateway.messageArrived("pumps/PUMP-001/telemetry", new MqttMessage("{}".getBytes())));
        assertDoesNotThrow(() -> gateway.messageArrived("pumps/PUMP-001/acks", new MqttMessage("{}".getBytes())));
    }

    @Test
    void publishingWhileDisconnectedFailsClearly() {
        assertThrows(CommandPublishException.class, () -> gateway.publishCommand("PUMP-001", "{}".getBytes()));
    }
}
