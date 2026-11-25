package com.vsp.catalog.setting.domain;

import java.time.Instant;

/** Cacheable view of one setting. */
public record Setting(
        Long id,
        String key,
        String value,
        ValueType valueType,
        String description,
        boolean publicSetting,
        long version,
        Instant updatedAt,
        String updatedBy) {}
