-- PostgreSQL: psql -d campusgigs -f sql/migrations/001_password_reset_tokens.sql
CREATE TABLE IF NOT EXISTS PASSWORD_RESET_TOKENS (
    user_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL PRIMARY KEY,
    expires_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_password_reset_user UNIQUE (user_id),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id)
        REFERENCES USERS(user_id) ON DELETE CASCADE
);
