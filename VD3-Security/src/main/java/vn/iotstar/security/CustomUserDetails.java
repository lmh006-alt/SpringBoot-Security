package vn.iotstar.security;

import java.util.Collection;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import vn.iotstar.entity.User;

@Getter
public class CustomUserDetails implements UserDetails, CredentialsContainer {
    private static final long serialVersionUID = 1L;
    private final Long id;
    private final String username;
    private String password;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(User user) {
        id = user.getId();
        username = user.getUsername() == null || user.getUsername().isBlank()
            ? user.getEmail() : user.getUsername();
        password = user.getPassword();
        enabled = user.isEnabled();
        String role = user.getRole().getName();
        authorities = List.of(new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role));
    }

    public boolean isAdmin() {
        return authorities.stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    @Override
    public void eraseCredentials() {
        password = null;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CustomUserDetails details && id.equals(details.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
