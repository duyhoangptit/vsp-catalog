package com.vsp.catalog.shared.audit;

import java.util.Optional;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Auditor = JWT {@code preferred_username}, else {@code sub}; {@code system} outside a request. */
@Component("catalogAuditorAware")
public class CatalogAuditorAware implements AuditorAware<String> {

    public static final String SYSTEM = "system";

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of(currentUser());
    }

    public static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            String name = jwt.getToken().getClaimAsString("preferred_username");
            return truncate(name != null && !name.isBlank() ? name : jwt.getName());
        }
        if (auth != null
                && auth.isAuthenticated()
                && auth.getName() != null
                && !"anonymousUser".equals(auth.getName())) {
            return truncate(auth.getName());
        }
        return SYSTEM;
    }

    private static String truncate(String s) {
        return s.length() <= 100 ? s : s.substring(0, 100);
    }
}
