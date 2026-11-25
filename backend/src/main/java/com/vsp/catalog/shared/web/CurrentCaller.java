package com.vsp.catalog.shared.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Permission checks for endpoints that filter rather than reject (e.g. non-public settings). */
@Component
public class CurrentCaller {

    public boolean has(String... permissions) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (var a : auth.getAuthorities()) {
            for (String p : permissions) {
                if (p.equals(a.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }
}
