package vn.bluemoon.account;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import vn.bluemoon.resident.api.ApartmentAccess;
import vn.bluemoon.resident.api.AuthenticatedActor;
import org.springframework.jdbc.core.JdbcTemplate;

/** Uses the account filter's database-validated ACTIVE session and current roles. */
@Component
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentAccessAdapter implements ApartmentAccess, AuthenticatedActor {
    private final JdbcTemplate jdbc;
    public ResidentAccessAdapter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override public void requireRead() { requireResidentManagement(); }
    @Override public void requireWrite() { requireResidentManagement(); }
    @Override public long requireId() {
        requireResidentManagement();
        var ids = jdbc.query("SELECT id FROM users WHERE username=? AND status='ACTIVE'", (rs, row) -> rs.getLong(1),
                SecurityContextHolder.getContext().getAuthentication().getName());
        if (ids.size() != 1) throw new AuthenticationCredentialsNotFoundException("Active account required");
        return ids.getFirst();
    }
    @Override public java.util.Map<Long, String> displayNames(java.util.Collection<Long> ids) {
        requireResidentManagement();
        if (ids.isEmpty()) return java.util.Map.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        java.util.Map<Long, String> names = new java.util.HashMap<>();
        jdbc.query("SELECT id,full_name FROM users WHERE id IN (" + placeholders + ")", rs -> {
            names.put(rs.getLong(1), rs.getString(2));
        }, ids.toArray());
        return names;
    }

    private void requireResidentManagement() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken)
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        boolean allowed = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                        || authority.getAuthority().equals("ROLE_MANAGER"));
        if (!allowed) throw new AccessDeniedException("Resident management permission required");
    }
}
