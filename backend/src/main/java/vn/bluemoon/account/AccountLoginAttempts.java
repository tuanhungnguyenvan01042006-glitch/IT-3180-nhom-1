package vn.bluemoon.account;

import java.sql.Timestamp;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountLoginAttempts {
    private final JdbcTemplate jdbc;

    AccountLoginAttempts(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Long reserve(long accountId) {
        // Lock just this account and commit the reservation before password verification.
        var windows = jdbc.query("""
                SELECT login_attempt_count, login_window_generation, login_window_expires_at
                FROM users WHERE id = ? FOR UPDATE
                """, (rs, row) -> new Window(rs.getInt(1), rs.getLong(2), rs.getTimestamp(3)), accountId);
        if (windows.isEmpty()) return null;
        Window window = windows.getFirst();
        Timestamp now = jdbc.queryForObject("SELECT CURRENT_TIMESTAMP", Timestamp.class);
        if (window.expiresAt() == null || !window.expiresAt().after(now)) {
            long generation = window.generation() + 1;
            Timestamp expiresAt = Timestamp.from(now.toInstant().plus(LoginAttemptLimiter.WINDOW_DURATION));
            jdbc.update("""
                    UPDATE users SET login_attempt_count = 1, login_window_generation = ?, login_window_expires_at = ?
                    WHERE id = ?
                    """, generation, expiresAt, accountId);
            return generation;
        }
        if (window.count() >= LoginAttemptLimiter.MAX_ATTEMPTS) return null;
        jdbc.update("UPDATE users SET login_attempt_count = login_attempt_count + 1 WHERE id = ?", accountId);
        return window.generation();
    }

    void succeeded(long accountId, long generation) {
        jdbc.update("""
                UPDATE users SET login_attempt_count = 0, login_window_expires_at = NULL
                WHERE id = ? AND login_window_generation = ?
                """, accountId, generation);
    }

    private record Window(int count, long generation, Timestamp expiresAt) {}
}
