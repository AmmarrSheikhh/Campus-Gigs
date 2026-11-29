IF DB_ID(N'CampusGigs') IS NULL
    CREATE DATABASE CampusGigs;
GO
USE CampusGigs;
GO

CREATE TABLE USERS (
    user_id INT IDENTITY PRIMARY KEY,
    role VARCHAR(20) NOT NULL,
    full_name NVARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    token_balance DECIMAL(12,2) NOT NULL DEFAULT 1000.00,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT ck_user_role CHECK (role IN ('CLIENT','FREELANCER','ADMINISTRATOR')),
    CONSTRAINT ck_account_status CHECK (account_status IN ('ACTIVE','SUSPENDED'))
    ,CONSTRAINT ck_user_balance CHECK (token_balance >= 0)
);

CREATE TABLE PASSWORD_RESET_TOKENS (
    user_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL PRIMARY KEY,
    expires_at DATETIME2 NOT NULL,
    CONSTRAINT uq_password_reset_user UNIQUE (user_id),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id)
        REFERENCES USERS(user_id) ON DELETE CASCADE
);

CREATE TABLE CLIENT_PROFILES (
    client_id INT PRIMARY KEY,
    department VARCHAR(80) NULL,
    campus_block VARCHAR(50) NULL,
    CONSTRAINT fk_client_user FOREIGN KEY (client_id) REFERENCES USERS(user_id)
);

CREATE TABLE FREELANCER_PROFILES (
    freelancer_id INT PRIMARY KEY,
    bio NVARCHAR(MAX) NULL,
    hourly_rate DECIMAL(8,2) NOT NULL DEFAULT 0.00,
    avg_rating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_freelancer_user FOREIGN KEY (freelancer_id) REFERENCES USERS(user_id)
);

CREATE TABLE ADMIN_PROFILES (
    admin_id INT PRIMARY KEY,
    admin_code VARCHAR(40) NOT NULL,
    CONSTRAINT fk_admin_user FOREIGN KEY (admin_id) REFERENCES USERS(user_id)
);

CREATE TABLE SKILLS (
    skill_id INT IDENTITY PRIMARY KEY,
    skill_name VARCHAR(60) NOT NULL UNIQUE
);

CREATE TABLE FREELANCER_SKILLS (
    freelancer_id INT NOT NULL,
    skill_id INT NOT NULL,
    PRIMARY KEY (freelancer_id, skill_id),
    CONSTRAINT fk_fs_freelancer FOREIGN KEY (freelancer_id) REFERENCES FREELANCER_PROFILES(freelancer_id),
    CONSTRAINT fk_fs_skill FOREIGN KEY (skill_id) REFERENCES SKILLS(skill_id)
);

CREATE TABLE GIGS (
    gig_id INT IDENTITY PRIMARY KEY,
    client_id INT NOT NULL,
    assigned_freelancer_id INT NULL,
    title VARCHAR(160) NOT NULL,
    description NVARCHAR(MAX) NULL,
    budget_tokens DECIMAL(12,2) NOT NULL,
    deadline DATETIME2 NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    submission_notes NVARCHAR(MAX) NULL,
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT ck_gig_status CHECK (status IN ('OPEN','IN_PROGRESS','SUBMITTED','DISPUTED','COMPLETED','CANCELLED')),
    CONSTRAINT fk_gig_client FOREIGN KEY (client_id) REFERENCES USERS(user_id),
    CONSTRAINT fk_gig_freelancer FOREIGN KEY (assigned_freelancer_id) REFERENCES USERS(user_id)
);

CREATE INDEX ix_gigs_status_deadline ON GIGS(status, deadline);

CREATE TABLE GIG_SKILLS (
    gig_id INT NOT NULL,
    skill_id INT NOT NULL,
    PRIMARY KEY (gig_id, skill_id),
    CONSTRAINT fk_gig_skill_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
    CONSTRAINT fk_gig_skill_skill FOREIGN KEY (skill_id) REFERENCES SKILLS(skill_id)
);

CREATE TABLE GIG_APPLICATIONS (
    application_id INT IDENTITY PRIMARY KEY,
    gig_id INT NOT NULL,
    freelancer_id INT NOT NULL,
    cover_note NVARCHAR(MAX) NOT NULL,
    bid_tokens DECIMAL(12,2) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT uq_gig_application_pair UNIQUE (gig_id, freelancer_id),
    CONSTRAINT ck_gig_application_status CHECK (status IN ('PENDING','ACCEPTED','REJECTED')),
    CONSTRAINT fk_gig_application_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
    CONSTRAINT fk_gig_application_freelancer FOREIGN KEY (freelancer_id)
        REFERENCES FREELANCER_PROFILES(freelancer_id)
);

CREATE TABLE ESCROW_TRANSACTIONS (
    transaction_id INT IDENTITY PRIMARY KEY,
    gig_id INT NOT NULL UNIQUE,
    client_id INT NOT NULL,
    freelancer_id INT NULL,
    amount_tokens DECIMAL(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT ck_escrow_status CHECK (status IN ('HELD','FROZEN','RELEASED','REFUNDED','SPLIT')),
    CONSTRAINT fk_escrow_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
    CONSTRAINT fk_escrow_client FOREIGN KEY (client_id) REFERENCES USERS(user_id),
    CONSTRAINT fk_escrow_freelancer FOREIGN KEY (freelancer_id) REFERENCES USERS(user_id)
);

CREATE TABLE LEDGER_ENTRIES (
    entry_id INT IDENTITY PRIMARY KEY,
    user_id INT NOT NULL,
    gig_id INT NOT NULL,
    type VARCHAR(20) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    balance_after DECIMAL(12,2) NULL,
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT ck_ledger_type CHECK (type IN ('LOCK','REFUND','RELEASE','OVERRIDE')),
    CONSTRAINT fk_ledger_user FOREIGN KEY (user_id) REFERENCES USERS(user_id),
    CONSTRAINT fk_ledger_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id)
);

CREATE TABLE DISPUTES (
    dispute_id INT IDENTITY PRIMARY KEY,
    gig_id INT NOT NULL,
    raised_by_user_id INT NOT NULL,
    reason NVARCHAR(MAX) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    resolution_notes NVARCHAR(MAX) NULL,
    resolved_by_admin_id INT NULL,
    created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
    resolved_at DATETIME2 NULL,
    CONSTRAINT ck_dispute_status CHECK (status IN ('OPEN','RESOLVED')),
    CONSTRAINT fk_dispute_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
    CONSTRAINT fk_dispute_user FOREIGN KEY (raised_by_user_id) REFERENCES USERS(user_id),
    CONSTRAINT fk_dispute_admin FOREIGN KEY (resolved_by_admin_id) REFERENCES USERS(user_id)
);
