package com.smartstudy.common.security;

import com.smartstudy.user.model.User;
import com.smartstudy.user.model.UserStatus;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The signed-in user as Spring Security sees it. It is stored inside the session (in PostgreSQL),
 * so it is {@link java.io.Serializable} and holds only small, non-sensitive values. The password hash is
 * erased after login ({@link CredentialsContainer}).
 */
public final class AppUserPrincipal implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String email;
    private final String role;
    private final boolean active;
    private String passwordHash;

    public AppUserPrincipal(UUID id, String email, String passwordHash, String role, boolean active) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
    }

    public static AppUserPrincipal from(User user) {
        return new AppUserPrincipal(user.id(), user.email(), user.passwordHash(), user.role().name(),
                user.status() == UserStatus.ACTIVE);
    }

    public UUID getId() {
        return id;
    }

    public String getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }
}
