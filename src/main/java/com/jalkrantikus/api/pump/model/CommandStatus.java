package com.jalkrantikus.api.pump.model;

/**
 * Life of a pump command: PENDING (saved) → SENT (accepted by the broker) → ACKNOWLEDGED (the gateway has it)
 * → DONE or FAILED (the gateway's outcome). EXPIRED: no outcome before the command's expiry.
 * FAILED is also used when the broker could not be reached at all.
 */
public enum CommandStatus {
    PENDING, SENT, ACKNOWLEDGED, DONE, FAILED, EXPIRED;

    /** Still waiting for the gateway. */
    public boolean isOpen() {
        return this == PENDING || this == SENT || this == ACKNOWLEDGED;
    }
}
