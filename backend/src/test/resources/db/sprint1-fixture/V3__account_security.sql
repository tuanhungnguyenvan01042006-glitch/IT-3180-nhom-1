-- TEST ONLY: schema snapshot, not an authentication implementation.
ALTER TABLE users ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0;
INSERT INTO roles (name) VALUES ('ADMIN'), ('ACCOUNTANT'), ('MANAGER');
