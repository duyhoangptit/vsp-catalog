package com.vsp.catalog.clock.application;

import com.vsp.catalog.clock.adapter.out.persistence.SystemClockChangeEntity;
import com.vsp.catalog.clock.adapter.out.persistence.SystemClockChangeRepository;
import com.vsp.catalog.clock.domain.ClockOverrideMessage;
import com.vsp.catalog.clock.domain.ClockState;
import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.infra.RedisGuard;
import com.vsp.catalog.shared.time.CatalogClock;
import com.vsp.catalog.shared.time.ClockMode;
import com.vsp.catalog.shared.time.ClockProperties;
import com.vsp.catalog.shared.web.CatalogException;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Owns the VSP system clock override. PostgreSQL ({@code system_clock_change}) is the source of truth; Redis key
 * {@code vsp:clock:override} + topic {@code vsp:clock} carry it to every service. A periodic reconcile re-applies the
 * DB state and re-seeds the Redis key (Redis restart / flush, other replicas, missed messages).
 */
@Service
public class SystemClockService {

    private static final Logger log = LoggerFactory.getLogger(SystemClockService.class);
    /** Safety rail: overrides further than this from real time are rejected. */
    static final Duration MAX_SHIFT = Duration.ofDays(3_660);

    private final CatalogClock clock;
    private final ClockProperties props;
    private final SystemClockChangeRepository history;
    private final RedissonClient redisson;
    private final RedisGuard redis;
    private final JsonMapper json;
    private volatile SystemClockChangeEntity current;
    private volatile Integer listenerId;

    public SystemClockService(
            CatalogClock clock,
            ClockProperties props,
            SystemClockChangeRepository history,
            RedissonClient redisson,
            RedisGuard redis,
            JsonMapper json,
            MeterRegistry meters) {
        this.clock = clock;
        this.props = props;
        this.history = history;
        this.redisson = redisson;
        this.redis = redis;
        this.json = json;
        Gauge.builder("catalog.clock.override.active", clock, c -> c.mode() == ClockMode.SYSTEM ? 0 : 1)
                .description("1 while the system clock is overridden")
                .register(meters);
    }

    public ClockState state() {
        SystemClockChangeEntity c = current;
        return new ClockState(
                clock.mode(),
                clock.instant(),
                clock.realInstant(),
                clock.fixedInstant(),
                clock.mode() == ClockMode.OFFSET ? clock.offset().toString() : null,
                props.overrideEnabled(),
                c == null ? null : c.getChangedBy(),
                c == null ? null : c.getChangedAt(),
                c == null ? null : c.getNote());
    }

    public ClockState override(ClockMode mode, Instant fixedInstant, String offset, String note, String actor) {
        requireEnabled();
        Instant target;
        String normalizedOffset = null;
        switch (mode) {
            case FIXED -> {
                if (fixedInstant == null) {
                    throw CatalogException.field("fixed_instant", "is required for FIXED");
                }
                target = fixedInstant;
            }
            case OFFSET -> {
                Duration d;
                try {
                    d = ClockProperties.parseOffset(offset);
                } catch (IllegalStateException e) {
                    throw CatalogException.field("offset", e.getMessage());
                }
                normalizedOffset = d.toString();
                target = clock.realInstant().plus(d);
            }
            default -> throw CatalogException.field("mode", "must be FIXED or OFFSET (DELETE resets to SYSTEM)");
        }
        if (Duration.between(clock.realInstant(), target).abs().compareTo(MAX_SHIFT) > 0) {
            throw CatalogException.field("mode", "target time must be within 10 years of real time");
        }
        return change(new SystemClockChangeEntity(
                mode,
                mode == ClockMode.FIXED ? fixedInstant : null,
                normalizedOffset,
                actor,
                clock.realInstant(),
                note));
    }

    public ClockState reset(String note, String actor) {
        requireEnabled();
        return change(new SystemClockChangeEntity(ClockMode.SYSTEM, null, null, actor, clock.realInstant(), note));
    }

    public Page<SystemClockChangeEntity> history(Pageable pageable) {
        return history.findAllByOrderByIdDesc(pageable);
    }

    private ClockState change(SystemClockChangeEntity change) {
        SystemClockChangeEntity saved = history.save(change);
        applyLocally(saved);
        publish(saved);
        log.warn("System clock changed by {}: {} -> now = {}", saved.getChangedBy(), saved.getMode(), clock.instant());
        return state();
    }

    private void requireEnabled() {
        if (!props.overrideEnabled()) {
            throw new CatalogException(ErrorCode.NOT_FOUND, "System clock override is disabled in this environment");
        }
    }

    private void applyLocally(SystemClockChangeEntity c) {
        switch (c.getMode()) {
            case SYSTEM -> clock.apply(props);
            case FIXED -> clock.setFixed(c.getFixedInstant());
            case OFFSET -> clock.setOffset(Duration.parse(c.getOffset()));
        }
        current = c;
    }

    private ClockOverrideMessage message(SystemClockChangeEntity c) {
        return new ClockOverrideMessage(
                c.getMode().name(), c.getFixedInstant(), c.getOffset(), c.getChangedBy(), c.getChangedAt());
    }

    /** SYSTEM: delete the key (consumers fall back to their configured mode); else store it. Then broadcast. */
    private void publish(SystemClockChangeEntity c) {
        String payload = json.writeValueAsString(message(c));
        redis.run(() -> {
            if (c.getMode() == ClockMode.SYSTEM) {
                redisson.getBucket(props.redisKey(), StringCodec.INSTANCE).delete();
            } else {
                redisson.getBucket(props.redisKey(), StringCodec.INSTANCE).set(payload);
            }
            topic().publish(payload);
        });
    }

    private RTopic topic() {
        return redisson.getTopic(props.topic(), StringCodec.INSTANCE);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!props.overrideEnabled()) {
            return;
        }
        reconcile();
        subscribe();
    }

    /** Other catalog replicas change the clock → follow (the DB row is re-read, the message is only a trigger). */
    void subscribe() {
        if (listenerId != null) {
            return;
        }
        redis.run(() -> listenerId = topic().addListener(String.class, (channel, msg) -> {
            try {
                reconcileLocal();
            } catch (RuntimeException e) {
                log.warn("Clock reconcile after broadcast failed", e);
            }
        }));
    }

    @Scheduled(
            fixedDelayString = "${catalog.clock.reconcile-interval:60s}",
            initialDelayString = "${catalog.clock.reconcile-interval:60s}")
    public void scheduledReconcile() {
        if (props.overrideEnabled()) {
            reconcile();
            subscribe();
        }
    }

    /** Re-apply the DB state locally and make sure the Redis key reflects it. */
    void reconcile() {
        Optional<SystemClockChangeEntity> latest = reconcileLocal();
        latest.ifPresent(c -> {
            String expected = c.getMode() == ClockMode.SYSTEM ? null : json.writeValueAsString(message(c));
            redis.run(() -> {
                var bucket = redisson.getBucket(props.redisKey(), StringCodec.INSTANCE);
                if (!Objects.equals(bucket.get(), expected)) {
                    if (expected == null) {
                        bucket.delete();
                    } else {
                        bucket.set(expected);
                        topic().publish(expected);
                    }
                    log.info("Re-seeded Redis key {} from the database", props.redisKey());
                }
            });
        });
    }

    private Optional<SystemClockChangeEntity> reconcileLocal() {
        Optional<SystemClockChangeEntity> latest = history.findFirstByOrderByIdDesc();
        latest.ifPresent(c -> {
            SystemClockChangeEntity cur = current;
            if (cur == null || !cur.getId().equals(c.getId())) {
                applyLocally(c);
                if (c.getMode() != ClockMode.SYSTEM) {
                    log.warn("System clock override active: {} -> now = {}", c.getMode(), clock.instant());
                }
            }
        });
        return latest;
    }
}
