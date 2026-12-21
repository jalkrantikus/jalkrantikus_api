package com.jalkrantikus.api.pump.mqtt;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jalkrantikus.api.config.MqttProperties;
import com.jalkrantikus.api.pump.service.CommandAckService;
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
 * The API's single connection to the MQTT broker.
 * <ul>
 *   <li>Receives pumps/+/telemetry and hands each reading to {@link TelemetryIngestionService}.</li>
 *   <li>Receives pumps/+/acks and hands each command outcome to {@link CommandAckService}.</li>
 *   <li>Publishes commands to pumps/{deviceId}/commands ({@link PumpCommandPublisher}).</li>
 * </ul>
 * The device id is always taken from the topic, which the broker's ACL restricts to the device's own login.
 * Startup never waits for the broker: connection is retried in the background, and Paho reconnects after drops.
 */
@Component
@ConditionalOnProperty(prefix = "mqtt", name = "enabled", havingValue = "true")
public class MqttGateway implements SmartLifecycle, MqttCallbackExtended, PumpCommandPublisher {
    static final Pattern TELEMETRY_TOPIC = Pattern.compile("^pumps/([A-Za-z0-9_-]{3,64})/telemetry$");
    static final Pattern ACK_TOPIC = Pattern.compile("^pumps/([A-Za-z0-9_-]{3,64})/acks$");
    static final int COMMAND_QOS = 1;
    private static final long RETRY_SECONDS = 10;
    /** Longest a publish waits for the broker's acknowledgement before the command is reported as failed. */
    private static final long PUBLISH_TIMEOUT_MS = 10_000;
    private static final Logger log = LoggerFactory.getLogger(MqttGateway.class);

    private final MqttProperties props;
    private final TelemetryIngestionService ingestion;
    private final CommandAckService acks;
    private volatile boolean running;
    private volatile MqttClient client;
    private ScheduledExecutorService executor;

    public MqttGateway(MqttProperties props, TelemetryIngestionService ingestion, CommandAckService acks) {
        this.props = props;
        this.ingestion = ingestion;
        this.acks = acks;
    }

    @Override
    public synchronized void start() {
        try {
            client = new MqttClient(props.brokerUrl(), props.clientId(), new MemoryPersistence());
        } catch (MqttException e) {
            throw new IllegalStateException("Invalid MQTT broker URL or client id", e);
        }
        client.setCallback(this);
        client.setTimeToWait(PUBLISH_TIMEOUT_MS);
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
        // Persistent session: the broker keeps QoS 1 readings and acks queued while the API is down or restarting.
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
            subscribe(props.topic(), reconnect);
            subscribe(props.ackTopic(), reconnect);
        });
    }

    /** Each filter separately, so a broker ACL that refuses one (e.g. acks not yet allowed) doesn't stop the other. */
    private void subscribe(String filter, boolean reconnect) {
        if (filter == null || filter.isBlank()) return;
        try {
            client.subscribe(filter, props.qos());
            log.info("Subscribed to {} (QoS {}){}", filter, props.qos(), reconnect ? " after reconnect" : "");
        } catch (MqttException e) {
            log.error("Could not subscribe to {}: {}. Check the broker ACL allows the API to read it.", filter, e.getMessage());
        }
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
            if (m.matches()) {
                TelemetryIngestionService.Result result = ingestion.ingest(m.group(1), message.getPayload());
                log.debug("Telemetry on {}: {}", topic, result);
                return;
            }
            m = ACK_TOPIC.matcher(topic);
            if (m.matches()) {
                CommandAckService.Result result = acks.handle(m.group(1), message.getPayload());
                log.debug("Command ack on {}: {}", topic, result);
                return;
            }
            log.warn("Ignoring message on unexpected topic {}", topic);
        } catch (RuntimeException e) {
            log.error("Failed to process message from {}", topic, e);
        }
    }

    @Override
    public void publishCommand(String deviceId, byte[] payload) {
        MqttClient c = client;
        if (c == null || !c.isConnected()) {
            throw new CommandPublishException("Not connected to the MQTT broker", null);
        }
        MqttMessage message = new MqttMessage(payload);
        message.setQos(COMMAND_QOS);
        message.setRetained(false);
        try {
            // Blocks until the broker acknowledges (PUBACK) or PUBLISH_TIMEOUT_MS passes.
            c.publish(commandTopic(deviceId), message);
        } catch (MqttException e) {
            throw new CommandPublishException("MQTT broker did not accept the command: " + e.getMessage(), e);
        }
    }

    static String commandTopic(String deviceId) {
        return "pumps/" + deviceId + "/commands";
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // publishCommand waits for the broker's acknowledgement itself.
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
