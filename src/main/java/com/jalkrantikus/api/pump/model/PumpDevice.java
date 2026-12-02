package com.jalkrantikus.api.pump.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A pump gateway, identified on MQTT by {@code deviceId} (the middle segment of pumps/{deviceId}/telemetry). */
@Entity
@Table(name = "pump_devices")
public class PumpDevice {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 64)
    private String deviceId;

    @Column(nullable = false, length = 36)
    private String ownerUserId;

    @Column(length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private Instant createdAt;
    private Instant lastSeenAt;

    public String getId() { return id; }
    public void setId(String v) { id = v; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String v) { deviceId = v; }
    public String getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(String v) { ownerUserId = v; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { createdAt = v; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant v) { lastSeenAt = v; }
}
