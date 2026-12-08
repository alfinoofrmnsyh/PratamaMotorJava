package com.pratamamotor.api.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static JwtAuthFilter.AuthenticatedPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof JwtAuthFilter.AuthenticatedPrincipal principal) {
            return principal;
        }
        return new JwtAuthFilter.AuthenticatedPrincipal(0, "system", "System", "ADMIN");
    }

    public static int currentUserId() {
        return currentPrincipal().userId();
    }

    public static String currentUsername() {
        return currentPrincipal().username();
    }
}
