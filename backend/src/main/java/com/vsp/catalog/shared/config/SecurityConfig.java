package com.vsp.catalog.shared.config;

import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.web.ProblemFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless resource server for JWTs issued by identity-service (ES256, JWKS). Authorities: every entry of claim
 * {@code perms} as-is (e.g. {@code catalog.lookup.manage}, see {@link CatalogPermissions}), {@code roles} as
 * {@code ROLE_x}, {@code scope} as {@code SCOPE_x}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    /** Granted to everyone when security is disabled (local runs). */
    public static final String LOCAL_ADMIN = "LOCAL_ADMIN";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityProperties props, Environment env)
            throws Exception {
        http.csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .exceptionHandling(
                        e -> e.authenticationEntryPoint((req, res, ex) -> write(res, ErrorCode.UNAUTHORIZED, 401))
                                .accessDeniedHandler((req, res, ex) -> write(res, ErrorCode.FORBIDDEN, 403)));

        if (!props.enabled()) {
            if (Arrays.asList(env.getActiveProfiles()).contains("prod")) {
                throw new IllegalStateException("catalog.security.enabled=false is not allowed with profile 'prod'");
            }
            log.warn("SECURITY DISABLED (catalog.security.enabled=false): every caller is an admin. Local use only.");
            List<GrantedAuthority> everything = java.util.stream.Stream.concat(
                            CatalogPermissions.ALL.stream(), java.util.stream.Stream.of(LOCAL_ADMIN))
                    .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                    .toList();
            http.anonymous(a -> a.principal("local-dev").authorities(everything))
                    .authorizeHttpRequests(a -> a.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(a -> {
                    a.requestMatchers(
                                    "/actuator/health/**",
                                    "/actuator/prometheus",
                                    "/v3/api-docs/**",
                                    "/swagger-ui/**",
                                    "/swagger-ui.html")
                            .permitAll();
                    // logos are referenced from <img> tags, which cannot carry a bearer token
                    a.requestMatchers(HttpMethod.GET, "/api/v1/banks/*/logo").permitAll();
                    // writes: one permission per area (identity application "catalog")
                    a.requestMatchers("/api/v1/admin/lookup-types/**").hasAuthority(CatalogPermissions.LOOKUP_MANAGE);
                    a.requestMatchers(
                                    "/api/v1/admin/calendars/**",
                                    "/api/v1/admin/holidays/**",
                                    "/api/v1/admin/overrides/**")
                            .hasAuthority(CatalogPermissions.CALENDAR_MANAGE);
                    a.requestMatchers(
                                    "/api/v1/admin/countries/**",
                                    "/api/v1/admin/currencies/**",
                                    "/api/v1/admin/banks/**",
                                    "/api/v1/admin/admin-units/**")
                            .hasAuthority(CatalogPermissions.REFERENCE_MANAGE);
                    a.requestMatchers("/api/v1/admin/settings/**").hasAuthority(CatalogPermissions.SETTING_MANAGE);
                    a.requestMatchers("/api/v1/admin/imports/**").hasAuthority(CatalogPermissions.IMPORT_EXECUTE);
                    a.requestMatchers("/api/v1/admin/system-clock/**").hasAuthority(CatalogPermissions.CLOCK_MANAGE);
                    a.requestMatchers("/api/v1/admin/**").denyAll();
                    if (props.readAuthority().isBlank()) {
                        a.requestMatchers("/api/v1/**").authenticated();
                    } else {
                        a.requestMatchers("/api/v1/**").hasAuthority(props.readAuthority());
                    }
                    a.anyRequest().denyAll();
                })
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(OAuth2ResourceServerProperties resourceServer, SecurityProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(
                        resourceServer.getJwt().getJwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .build();
        decoder.setJwtValidator(
                props.issuer().isBlank()
                        ? JwtValidators.createDefault()
                        : JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }

    static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new ClaimsAuthoritiesConverter());
        return converter;
    }

    static final class ClaimsAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {
        @Override
        public Collection<GrantedAuthority> convert(Jwt jwt) {
            List<GrantedAuthority> out = new ArrayList<>();
            List<String> perms = jwt.getClaimAsStringList("perms");
            if (perms != null) {
                perms.forEach(p -> out.add(new SimpleGrantedAuthority(p)));
            }
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles != null) {
                roles.forEach(r -> out.add(new SimpleGrantedAuthority("ROLE_" + r)));
            }
            String scope = jwt.getClaimAsString("scope");
            if (scope != null) {
                for (String s : scope.split(" ")) {
                    if (!s.isBlank()) {
                        out.add(new SimpleGrantedAuthority("SCOPE_" + s));
                    }
                }
            }
            return out;
        }
    }

    private static void write(jakarta.servlet.http.HttpServletResponse res, ErrorCode code, int status)
            throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write(ProblemFactory.toJson(code, status, null));
    }
}
