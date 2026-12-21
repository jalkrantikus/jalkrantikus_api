package com.jalkrantikus.api.pump.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A command sent to a pump gateway, and what the gateway reported back. */
@Entity
@Table(name = "pump_commands")
public class PumpCommand {
    /** Assigned before saving, because it is also the commandId sent to the gateway. */
    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "pump_device_id", nullable = false, length = 36)
    private String pumpDeviceId;

    @Column(name = "issued_by_user_id", nullable = false, length = 36)
    private String issuedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CommandType type;

    /** The params object as JSON, e.g. {} or {"seconds":60}. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String params;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CommandStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "sent_at")
    private Instant sentAt;
    @Column(name = "acked_at")
    private Instant ackedAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "result_message", length = 500)
    private String resultMessage;

    public String getId() { return id; }
    public void setId(String v) { id = v; }
    public String getPumpDeviceId() { return pumpDeviceId; }
    public void setPumpDeviceId(String v) { pumpDeviceId = v; }
    public String getIssuedByUserId() { return issuedByUserId; }
    public void setIssuedByUserId(String v) { issuedByUserId = v; }
    public CommandType getType() { return type; }
    public void setType(CommandType v) { type = v; }
    public String getParams() { return params; }
    public void setParams(String v) { params = v; }
    public CommandStatus getStatus() { return status; }
    public void setStatus(CommandStatus v) { status = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { createdAt = v; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant v) { expiresAt = v; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant v) { sentAt = v; }
    public Instant getAckedAt() { return ackedAt; }
    public void setAckedAt(Instant v) { ackedAt = v; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant v) { completedAt = v; }
    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String v) { resultMessage = v; }
}
