package com.vsp.catalog.shared.infra;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redis via Redisson — non-authoritative. Lazy initialization and short timeouts so the service
 * starts and keeps working while Redis is down.
 */
@Configuration(proxyBeanMethods = false)
class RedissonConfig {

    @Bean(destroyMethod = "shutdown")
    RedissonClient redissonClient(
            @Value("${catalog.redis.address}") String address,
            @Value("${catalog.redis.password:}") String password,
            @Value("${catalog.redis.timeout-ms:1000}") int timeoutMs) {
        Config config = new Config();
        config.setLazyInitialization(true);
        config.setCodec(StringCodec.INSTANCE);
        var server = config.useSingleServer();
        if (!password.isBlank()) {
            server.setPassword(password);
        }
        server.setAddress(address)
                .setTimeout(timeoutMs)
                .setConnectTimeout(timeoutMs)
                .setRetryAttempts(1)
                .setConnectionMinimumIdleSize(2)
                .setConnectionPoolSize(32);
        return Redisson.create(config);
    }
}
