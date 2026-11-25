package com.vsp.catalog.shared.infra;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param localTtl L1 Caffeine TTL; bounds staleness on a replica while Redis pub/sub is down
 * @param redisTtl L2 Redis TTL of a snapshot
 */
@ConfigurationProperties("catalog.cache")
public record CacheProperties(Duration localTtl, Duration redisTtl) {

    public CacheProperties {
        localTtl = localTtl == null ? Duration.ofMinutes(10) : localTtl;
        redisTtl = redisTtl == null ? Duration.ofHours(6) : redisTtl;
    }
}
