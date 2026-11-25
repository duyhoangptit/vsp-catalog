package com.vsp.catalog.shared.infra;

import java.util.AbstractMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Read-through two-level cache for catalog snapshots: L1 Caffeine (per replica) → L2 Redis (JSON) → loader (DB).
 *
 * <p>Redis is never required: every Redis call goes through {@link RedisGuard}. Writes call {@link #invalidate} inside
 * their transaction; the eviction runs <b>after commit</b> (Redis delete + L1 broadcast) and the Redis delete is
 * repeated shortly after, so a reader that loaded pre-commit data and re-populated Redis cannot keep it stale.
 */
@Component
public class SnapshotCache implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SnapshotCache.class);
    private static final String PREFIX = "catalog:snap:";
    private static final long SECOND_DELETE_DELAY_MS = 2_000;

    private final CacheManager cacheManager;
    private final RedissonClient redisson;
    private final RedisGuard redisGuard;
    private final CacheInvalidationBus bus;
    private final JsonMapper json;
    private final CacheProperties props;
    private final ScheduledExecutorService delayed = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "snapshot-cache-delayed-delete");
        t.setDaemon(true);
        return t;
    });

    public SnapshotCache(
            CacheManager cacheManager,
            RedissonClient redisson,
            RedisGuard redisGuard,
            CacheInvalidationBus bus,
            JsonMapper json,
            CacheProperties props) {
        this.cacheManager = cacheManager;
        this.redisson = redisson;
        this.redisGuard = redisGuard;
        this.bus = bus;
        this.json = json;
        this.props = props;
    }

    public <T> T get(String cacheName, String key, TypeReference<T> type, Supplier<T> loader) {
        Cache l1 = cacheManager.getCache(cacheName);
        if (l1 == null) {
            throw new IllegalArgumentException("Unknown cache " + cacheName);
        }
        // Cache.get(key, Callable) is synchronized per key on Caffeine: one loader per replica on a miss.
        try {
            return l1.get(key, () -> loadFromRedisOrSource(cacheName, key, type, loader));
        } catch (Cache.ValueRetrievalException e) {
            // unwrap loader failures (e.g. CatalogException NOT_FOUND) so they render as intended
            if (e.getCause() instanceof RuntimeException re) {
                throw re;
            }
            throw e;
        }
    }

    private <T> T loadFromRedisOrSource(String cacheName, String key, TypeReference<T> type, Supplier<T> loader) {
        String cached = redisGuard.call(() -> bucket(cacheName, key).get(), () -> null);
        if (cached != null) {
            try {
                return json.readValue(cached, type);
            } catch (RuntimeException e) {
                log.warn("Discarding unreadable Redis snapshot {}:{} ({})", cacheName, key, e.toString());
            }
        }
        T value = loader.get();
        if (value != null) {
            String serialized = json.writeValueAsString(value);
            redisGuard.run(() -> bucket(cacheName, key).set(serialized, props.redisTtl()));
        }
        return value;
    }

    /** Drops the snapshot everywhere; deferred to after commit (once per key) when called inside a transaction. */
    public void invalidate(String cacheName, String key) {
        defer(cacheName, key);
    }

    /** Drops every snapshot of {@code cacheName}. */
    public void invalidateAll(String cacheName) {
        defer(cacheName, null);
    }

    private void defer(String cacheName, String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            apply(cacheName, key);
            return;
        }
        @SuppressWarnings("unchecked")
        Set<Map.Entry<String, String>> pending =
                (Set<Map.Entry<String, String>>) TransactionSynchronizationManager.getResource(this);
        if (pending == null) {
            Set<Map.Entry<String, String>> created = new LinkedHashSet<>();
            TransactionSynchronizationManager.bindResource(this, created);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    created.forEach(e -> apply(e.getKey(), e.getValue()));
                }

                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(SnapshotCache.this);
                }
            });
            pending = created;
        }
        pending.add(new AbstractMap.SimpleImmutableEntry<>(cacheName, key));
    }

    private void apply(String cacheName, String key) {
        if (key == null) {
            clearNow(cacheName);
        } else {
            evictNow(cacheName, key);
        }
    }

    private void evictNow(String cacheName, String key) {
        deleteRedis(cacheName, key);
        bus.evict(cacheName, key);
        delayed.schedule(() -> deleteRedis(cacheName, key), SECOND_DELETE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private void clearNow(String cacheName) {
        Runnable del = () -> redisGuard.run(() -> redisson.getKeys().deleteByPattern(PREFIX + cacheName + ":*"));
        del.run();
        bus.clear(cacheName);
        delayed.schedule(del, SECOND_DELETE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private void deleteRedis(String cacheName, String key) {
        redisGuard.run(() -> bucket(cacheName, key).delete());
    }

    private RBucket<String> bucket(String cacheName, String key) {
        return redisson.getBucket(PREFIX + cacheName + ":" + key, StringCodec.INSTANCE);
    }

    @Override
    public void destroy() {
        delayed.shutdownNow();
    }
}
