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
