package com.vsp.catalog.shared.config;

import java.time.Clock;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** JPA auditing with timestamps from the Clock bean (replaces MySQL ON UPDATE CURRENT_TIMESTAMP). */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "catalogAuditorAware", dateTimeProviderRef = "catalogDateTimeProvider")
public class JpaConfig {

    @Bean
    DateTimeProvider catalogDateTimeProvider(Clock clock) {
        return () -> Optional.of(clock.instant());
    }
}
