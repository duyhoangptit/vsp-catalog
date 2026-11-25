package com.vsp.catalog.shared.time;

import java.time.Clock;
import java.util.Arrays;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

/** The ONLY place allowed to read the JVM clock (ArchUnit {@code ClockUsageArchTest}). */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    @Primary
    CatalogClock clock(ClockProperties properties, Environment environment) {
        boolean prod = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        if (prod && (properties.overrideEnabled() || properties.mode() != ClockMode.SYSTEM)) {
            throw new IllegalStateException(
                    "catalog.clock override / non-SYSTEM mode is not allowed with profile 'prod'");
        }
        CatalogClock clock = new CatalogClock(Clock.systemUTC());
        clock.apply(properties);
        return clock;
    }
}
