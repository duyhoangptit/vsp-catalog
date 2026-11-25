package com.vsp.catalog.shared.time;

public enum ClockMode {
    /** Real time. */
    SYSTEM,
    /** Frozen at a fixed instant. */
    FIXED,
    /** Real time shifted by an ISO-8601 duration. */
    OFFSET
}
