ALTER TABLE users ADD (
    login_attempt_count SMALLINT NOT NULL DEFAULT 0,
    login_window_generation BIGINT NOT NULL DEFAULT 0,
    login_window_expires_at DATETIME(6) NULL DEFAULT NULL
);
