package com.vsp.catalog.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled false = every request has every catalog permission (local only; refused with profile {@code prod})
 * @param issuer optional expected {@code iss}
 * @param readAuthority permission required for read APIs; blank = any authenticated caller
 */
@ConfigurationProperties("catalog.security")
public record SecurityProperties(boolean enabled, String issuer, String readAuthority) {

    public SecurityProperties {
        readAuthority = readAuthority == null ? "" : readAuthority;
        issuer = issuer == null ? "" : issuer;
    }
}
