package com.jalkrantikus.api.pump.model;

import java.time.Duration;

/**
 * The commands a pump gateway understands. Each one says how long it stays valid: the broker queues commands
 * for an offline gateway, and the gateway must ignore one that arrives after its expiry, so a START sent hours
 * ago never switches a motor on unexpectedly.
 */
public enum CommandType {
    /** Switch the motor on. No params. */
    START(Duration.ofMinutes(2)),
    /** Switch the motor off. No params. */
    STOP(Duration.ofMinutes(2)),
    /** Clear a latched fault on the starter. No params. */
    RESET_FAULT(Duration.ofMinutes(2)),
    /** Publish one telemetry reading right away. No params. */
    REQUEST_READING(Duration.ofMinutes(2)),
    /** Change how often telemetry is sent. Params: {"seconds": 10..3600}. */
    SET_INTERVAL(Duration.ofHours(24));

    public static final int MIN_INTERVAL_SECONDS = 10;
    public static final int MAX_INTERVAL_SECONDS = 3600;

    private final Duration validity;

    CommandType(Duration validity) {
        this.validity = validity;
    }

    public Duration validity() {
        return validity;
    }
}
