USE CampusGigs;
GO

IF OBJECT_ID(N'PASSWORD_RESET_TOKENS', N'U') IS NULL
BEGIN
    CREATE TABLE PASSWORD_RESET_TOKENS (
        user_id INT NOT NULL,
        token_hash CHAR(64) NOT NULL PRIMARY KEY,
        expires_at DATETIME2 NOT NULL,
        CONSTRAINT uq_password_reset_user UNIQUE (user_id),
        CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id)
            REFERENCES USERS(user_id) ON DELETE CASCADE
    );
END;
GO
