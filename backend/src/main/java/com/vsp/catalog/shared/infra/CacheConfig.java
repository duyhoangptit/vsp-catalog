package com.vsp.catalog.shared.infra;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.List;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** In-process L1 caches; cross-replica eviction via {@link CacheInvalidationBus}. */
@Configuration(proxyBeanMethods = false)
class CacheConfig {

    @Bean
    CacheManager cacheManager(CacheProperties props) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                cache(CacheNames.CATALOG_ITEMS, props, 5_000),
                cache(CacheNames.LOOKUP_TYPES, props, 10),
                cache(CacheNames.CALENDARS, props, 500),
                cache(CacheNames.REFERENCE, props, 20),
                cache(CacheNames.SETTINGS, props, 10)));
        return manager;
    }

    private static CaffeineCache cache(String name, CacheProperties props, long max) {
        return new CaffeineCache(
                name,
                Caffeine.newBuilder()
                        .maximumSize(max)
                        .expireAfterWrite(props.localTtl())
                        .recordStats()
                        .build());
    }
}
