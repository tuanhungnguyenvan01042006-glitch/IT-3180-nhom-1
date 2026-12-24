package vn.bluemoon.account;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class AccountSecurity {
    static final String USER_ID = "accountId";
    static final String VERSION = "authVersion";

    @Bean SecurityFilterChain security(HttpSecurity http, JdbcTemplate jdbc) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/api/auth/csrf", "/api/auth/login", "/api/accounts/register", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/parking/requests", "/api/parking/requests/**").hasAnyRole("ADMIN", "PARKING_MANAGER")
                .requestMatchers("/api/parking/preview", "/api/parking/publish").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/api/parking/**").hasAnyRole("ADMIN", "MANAGER", "PARKING_MANAGER")
                .requestMatchers("/api/utilities", "/api/utilities/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/api/fees", "/api/fees/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/api/payments", "/api/payments/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/api/statistics", "/api/statistics/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/resident-portal/payment-claims", "/api/resident-portal/voluntary-claims", "/api/resident-portal/vehicles").hasRole("RESIDENT")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/resident-portal/vehicles/*/stop").hasRole("RESIDENT")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/resident-portal/**").hasRole("RESIDENT")
                .requestMatchers("/api/resident-portal/**").denyAll()
                .requestMatchers("/api/account/me", "/api/account/password", "/api/auth/logout").authenticated()
                .anyRequest().hasAnyRole("ADMIN", "MANAGER"))
            .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) -> res.sendError(401)))
            .addFilterBefore(new SessionAccountFilter(jdbc), AnonymousAuthenticationFilter.class)
            .build();
    }

    static class SessionAccountFilter extends OncePerRequestFilter {
        private final JdbcTemplate jdbc;
        SessionAccountFilter(JdbcTemplate jdbc) { this.jdbc = jdbc; }
        @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
            var session = req.getSession(false);
            if (session != null && session.getAttribute(USER_ID) instanceof Long id && session.getAttribute(VERSION) instanceof Long version) {
                var active = jdbc.query("SELECT username FROM users WHERE id = ? AND status = 'ACTIVE' AND auth_version = ?", (rs, n) -> rs.getString(1), id, version);
                if (active.isEmpty()) session.invalidate();
                else {
                    List<SimpleGrantedAuthority> authorities = jdbc.query("SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ?", (rs, n) -> new SimpleGrantedAuthority("ROLE_" + rs.getString(1)), id);
                    if (!authorities.isEmpty()) SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(active.get(0), null, authorities));
                }
            }
            chain.doFilter(req, res);
        }
    }
}
