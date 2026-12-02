package com.jalkrantikus.api.pump.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One reading from a pump: per-phase voltage/current/power, frequency and the raw fault register. */
@Entity
@Table(name = "pump_telemetry")
public class PumpTelemetry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String pumpDeviceId;

    /** Time the device took the reading (falls back to receivedAt when the device sends none). */
    @Column(nullable = false)
    private Instant recordedAt;
    @Column(nullable = false)
    private Instant receivedAt;

    @Column(name = "voltage_r", nullable = false) private double voltageR;
    @Column(name = "voltage_y", nullable = false) private double voltageY;
    @Column(name = "voltage_b", nullable = false) private double voltageB;
    @Column(name = "current_r", nullable = false) private double currentR;
    @Column(name = "current_y", nullable = false) private double currentY;
    @Column(name = "current_b", nullable = false) private double currentB;
    @Column(name = "frequency", nullable = false) private double frequency;
    @Column(name = "fault", nullable = false) private int fault;

    @Column(name = "power_r") private Double powerR;
    @Column(name = "power_y") private Double powerY;
    @Column(name = "power_b") private Double powerB;
    private Double powerTotal;

    public Long getId() { return id; }
    public String getPumpDeviceId() { return pumpDeviceId; }
    public void setPumpDeviceId(String v) { pumpDeviceId = v; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant v) { recordedAt = v; }
    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant v) { receivedAt = v; }
    public double getVoltageR() { return voltageR; }
    public void setVoltageR(double v) { voltageR = v; }
    public double getVoltageY() { return voltageY; }
    public void setVoltageY(double v) { voltageY = v; }
    public double getVoltageB() { return voltageB; }
    public void setVoltageB(double v) { voltageB = v; }
    public double getCurrentR() { return currentR; }
    public void setCurrentR(double v) { currentR = v; }
    public double getCurrentY() { return currentY; }
    public void setCurrentY(double v) { currentY = v; }
    public double getCurrentB() { return currentB; }
    public void setCurrentB(double v) { currentB = v; }
    public double getFrequency() { return frequency; }
    public void setFrequency(double v) { frequency = v; }
    public int getFault() { return fault; }
    public void setFault(int v) { fault = v; }
    public Double getPowerR() { return powerR; }
    public void setPowerR(Double v) { powerR = v; }
    public Double getPowerY() { return powerY; }
    public void setPowerY(Double v) { powerY = v; }
    public Double getPowerB() { return powerB; }
    public void setPowerB(Double v) { powerB = v; }
    public Double getPowerTotal() { return powerTotal; }
    public void setPowerTotal(Double v) { powerTotal = v; }
}
