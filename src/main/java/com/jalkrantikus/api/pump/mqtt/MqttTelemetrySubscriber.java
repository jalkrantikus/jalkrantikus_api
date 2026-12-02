package com.jalkrantikus.api.pump.mqtt;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jalkrantikus.api.config.MqttProperties;
import com.jalkrantikus.api.pump.service.TelemetryIngestionService;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Subscribes to pumps/+/telemetry and hands each message to {@link TelemetryIngestionService}.
 * The device id is taken from the topic, which the broker's ACL restricts to the device's own login.
 * Startup never waits for the broker: connection is retried in the background, and Paho reconnects after drops.
 */
@Component
@ConditionalOnProperty(prefix = "mqtt", name = "enabled", havingValue = "true")
public class MqttTelemetrySubscriber implements SmartLifecycle, MqttCallbackExtended {
    static final Pattern TELEMETRY_TOPIC = Pattern.compile("^pumps/([A-Za-z0-9_-]{3,64})/telemetry$");
    private static final long RETRY_SECONDS = 10;
    private static final Logger log = LoggerFactory.getLogger(MqttTelemetrySubscriber.class);

    private final MqttProperties props;
    private final TelemetryIngestionService ingestion;
    private volatile boolean running;
    private MqttClient client;
    private ScheduledExecutorService executor;

    public MqttTelemetrySubscriber(MqttProperties props, TelemetryIngestionService ingestion) {
        this.props = props;
        this.ingestion = ingestion;
    }

    @Override
    public synchronized void start() {
        try {
            client = new MqttClient(props.brokerUrl(), props.clientId(), new MemoryPersistence());
        } catch (MqttException e) {
            throw new IllegalStateException("Invalid MQTT broker URL or client id", e);
        }
        client.setCallback(this);
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "mqtt-connect");
            t.setDaemon(true);
            return t;
        });
        running = true;
        executor.execute(this::connect);
    }

    private void connect() {
        if (!running) return;
        try {
            client.connect(options());
            log.info("Connected to MQTT broker {}", props.brokerUrl());
        } catch (MqttException e) {
            log.warn("MQTT broker {} unreachable ({}); retrying in {}s", props.brokerUrl(), e.getMessage(), RETRY_SECONDS);
            if (running) executor.schedule(this::connect, RETRY_SECONDS, TimeUnit.SECONDS);
        }
    }

    private MqttConnectOptions options() {
        MqttConnectOptions o = new MqttConnectOptions();
        o.setAutomaticReconnect(true);
        // Persistent session: the broker keeps QoS 1 readings queued while the API is down or restarting.
        o.setCleanSession(false);
        o.setKeepAliveInterval(30);
        o.setConnectionTimeout(10);
        if (props.username() != null && !props.username().isBlank()) {
            o.setUserName(props.username());
            o.setPassword(props.password() == null ? new char[0] : props.password().toCharArray());
        }
        return o;
    }

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        // Subscribe off the Paho callback thread; blocking calls on it can deadlock the client.
        executor.execute(() -> {
            try {
                client.subscribe(props.topic(), props.qos());
                log.info("Subscribed to {} (QoS {}){}", props.topic(), props.qos(), reconnect ? " after reconnect" : "");
            } catch (MqttException e) {
                log.error("Could not subscribe to {}: {}", props.topic(), e.getMessage());
            }
        });
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("MQTT connection lost ({}); reconnecting", cause == null ? "unknown" : cause.getMessage());
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        // Never throw from here: an exception makes Paho drop the connection.
        try {
            Matcher m = TELEMETRY_TOPIC.matcher(topic);
            if (!m.matches()) {
                log.warn("Ignoring message on unexpected topic {}", topic);
                return;
            }
            TelemetryIngestionService.Result result = ingestion.ingest(m.group(1), message.getPayload());
            log.debug("Telemetry on {}: {}", topic, result);
        } catch (RuntimeException e) {
            log.error("Failed to store telemetry from {}", topic, e);
        }
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // This client only subscribes.
    }

    @Override
    public synchronized void stop() {
        running = false;
        if (executor != null) executor.shutdownNow();
        if (client != null) {
            try {
                if (client.isConnected()) client.disconnect();
                client.close();
            } catch (MqttException e) {
                log.warn("Error while closing MQTT client: {}", e.getMessage());
            }
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
