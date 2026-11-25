package com.vsp.catalog.shared.config;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.util.Json;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * springdoc/swagger-core resolve schemas with their own Jackson 2 mapper, which does not see the application's
 * Jackson 3 {@code SNAKE_CASE} setting. Without this, /v3/api-docs advertises camelCase properties while the API
 * speaks snake_case, and clients generated from it (e.g. @vsp/api-catalog) would be wrong.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    ModelResolver snakeCaseModelResolver() {
        return new ModelResolver(Json.mapper().copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE));
    }
}
