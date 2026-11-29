USE CampusGigs;
GO

IF OBJECT_ID(N'NOTIFICATIONS', N'U') IS NULL
BEGIN
    CREATE TABLE NOTIFICATIONS (
        notification_id INT IDENTITY PRIMARY KEY,
        user_id INT NOT NULL,
        type VARCHAR(30) NOT NULL,
        message NVARCHAR(300) NOT NULL,
        gig_id INT NULL,
        is_read BIT NOT NULL DEFAULT 0,
        created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES USERS(user_id) ON DELETE CASCADE
    );
    CREATE INDEX ix_notifications_user ON NOTIFICATIONS(user_id, is_read, created_at);
END;
GO

IF OBJECT_ID(N'HIRE_REQUESTS', N'U') IS NULL
BEGIN
    CREATE TABLE HIRE_REQUESTS (
        request_id INT IDENTITY PRIMARY KEY,
        gig_id INT NOT NULL,
        client_id INT NOT NULL,
        freelancer_id INT NOT NULL,
        status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
        created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT ck_hire_request_status CHECK (status IN ('PENDING','ACCEPTED','DECLINED','CLOSED')),
        CONSTRAINT fk_hire_request_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
        CONSTRAINT fk_hire_request_client FOREIGN KEY (client_id) REFERENCES USERS(user_id),
        CONSTRAINT fk_hire_request_freelancer FOREIGN KEY (freelancer_id) REFERENCES USERS(user_id)
    );
    CREATE INDEX ix_hire_requests_freelancer ON HIRE_REQUESTS(freelancer_id, status);
END;
GO

-- Shared To do / Doing / Done board for each gig (client + hired freelancer)
IF OBJECT_ID(N'TASK_CARDS', N'U') IS NULL
BEGIN
    CREATE TABLE TASK_CARDS (
        card_id INT IDENTITY PRIMARY KEY,
        gig_id INT NOT NULL,
        title NVARCHAR(200) NOT NULL,
        status VARCHAR(10) NOT NULL DEFAULT 'TODO',
        created_by INT NOT NULL,
        created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT ck_task_card_status CHECK (status IN ('TODO','DOING','DONE')),
        CONSTRAINT fk_task_card_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
        CONSTRAINT fk_task_card_user FOREIGN KEY (created_by) REFERENCES USERS(user_id)
    );
    CREATE INDEX ix_task_cards_gig ON TASK_CARDS(gig_id);
END;
GO
