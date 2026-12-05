package com.smartstudy.common.security;

import com.smartstudy.common.exception.UnauthorizedException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The one place services get "who is calling?". The user id always comes from the server-side session,
 * <strong>never from the request body</strong>, so a student cannot act as someone else by editing JSON.
 */
@Component
public class CurrentUser {

    public UUID id() {
        return principal().getId();
    }

    public AppUserPrincipal principal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserPrincipal p) {
            return p;
        }
        throw new UnauthorizedException("UNAUTHENTICATED", "Please sign in to continue.");
    }

    public boolean isAdmin() {
        return "ADMIN".equals(principal().getRole());
    }
}
