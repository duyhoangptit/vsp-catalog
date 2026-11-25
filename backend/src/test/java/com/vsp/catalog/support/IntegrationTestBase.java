package com.vsp.catalog.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.vsp.catalog.CatalogApplication;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.storage.ObjectStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Real PostgreSQL 17 + Redis 7 (Testcontainers), in-memory object storage, JWTs via spring-security-test. */
@SpringBootTest(classes = CatalogApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTestBase.StorageConfig.class)
public abstract class IntegrationTestBase {

    @TestConfiguration(proxyBeanMethods = false)
    static class StorageConfig {
        @Bean
        ObjectStorage objectStorage() {
            return new InMemoryObjectStorage();
        }
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestContainers.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", TestContainers.POSTGRES::getUsername);
        registry.add("spring.datasource.password", TestContainers.POSTGRES::getPassword);
        registry.add("catalog.redis.address", TestContainers::redisAddress);
    }

    /** Staff token with only read access. */
    protected static RequestPostProcessor reader() {
        return jwt().jwt(j -> j.subject("reader").claim("preferred_username", "reader"));
    }

    /** Staff token with every catalog permission (role CATALOG_ADMIN). */
    protected static RequestPostProcessor admin() {
        return withPerms("admin", CatalogPermissions.ALL.toArray(String[]::new));
    }

    /** Staff token carrying exactly these identity permissions. */
    protected static RequestPostProcessor withPerms(String username, String... perms) {
        return jwt().jwt(j -> j.subject(username).claim("preferred_username", username))
                .authorities(java.util.Arrays.stream(perms)
                        .<org.springframework.security.core.GrantedAuthority>map(SimpleGrantedAuthority::new)
                        .toList());
    }
}
