package com.vsp.catalog.clock.domain;

import java.time.Instant;

/**
 * Cross-service contract published on Redis (JSON, snake_case). Consumers: every VSP service with a switchable clock
 * (e.g. vsp-notification-platform {@code ClockOverrideService}). Keep field names stable.
 *
 * <pre>{"mode":"FIXED","fixed_instant":"2027-12-31T16:00:00Z","offset":null,"changed_by":"admin","changed_at":"…"}</pre>
 *
 * @param mode SYSTEM, FIXED or OFFSET
 * @param offset ISO-8601 duration for OFFSET (e.g. P30D, -PT2H)
 * @param changedAt real (wall-clock) time of the change
 */
public record ClockOverrideMessage(
        String mode, Instant fixedInstant, String offset, String changedBy, Instant changedAt) {}
