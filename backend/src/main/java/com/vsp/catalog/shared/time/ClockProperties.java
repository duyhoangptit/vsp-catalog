package com.vsp.catalog.shared.time;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code catalog.clock.*}: startup mode and whether the runtime override API is enabled (never in production).
 *
 * @param redisKey Redis key holding the current override (read by every VSP service at startup)
 * @param topic Redis topic on which changes are broadcast
 */
@ConfigurationProperties("catalog.clock")
public record ClockProperties(
        ClockMode mode, Instant fixedInstant, String offset, boolean overrideEnabled, String redisKey, String topic) {

    public ClockProperties {
        mode = mode == null ? ClockMode.SYSTEM : mode;
        redisKey = redisKey == null || redisKey.isBlank() ? "vsp:clock:override" : redisKey;
        topic = topic == null || topic.isBlank() ? "vsp:clock" : topic;
    }

    public ClockProperties validate() {
        if (mode == ClockMode.FIXED && fixedInstant == null) {
            throw new IllegalStateException("catalog.clock.mode=fixed requires catalog.clock.fixed-instant");
        }
        if (mode == ClockMode.OFFSET) {
            parseOffset(offset);
        }
        return this;
    }

    public Duration offsetDuration() {
        return offset == null || offset.isBlank() ? Duration.ZERO : parseOffset(offset);
    }

    public static Duration parseOffset(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("offset is required (ISO-8601 duration, e.g. P30D, -PT2H)");
        }
        try {
            return Duration.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalStateException("offset must be an ISO-8601 duration (e.g. P30D, -PT2H): " + value, e);
        }
    }
}
