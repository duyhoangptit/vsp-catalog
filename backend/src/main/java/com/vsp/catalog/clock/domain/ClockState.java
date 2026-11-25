package com.vsp.catalog.clock.domain;

import com.vsp.catalog.shared.time.ClockMode;
import java.time.Instant;

/**
 * @param now time every service should be using
 * @param realNow wall-clock time
 */
public record ClockState(
        ClockMode mode,
        Instant now,
        Instant realNow,
        Instant fixedInstant,
        String offset,
        boolean overrideEnabled,
        String changedBy,
        Instant changedAt,
        String note) {}
