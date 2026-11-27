
CREATE DATABASE IF NOT EXISTS campus_gigs;

USE campus_gigs;

CREATE TABLE IF NOT EXISTS USERS (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    role VARCHAR(30) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    token_balance DECIMAL(10,2) NOT NULL DEFAULT 500.00,
    account_status BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS CLIENT_PROFILES (
    client_id INT PRIMARY KEY,
    department VARCHAR(80),
    campus_block VARCHAR(50),

    CONSTRAINT fk_client_user
    FOREIGN KEY(client_id)
    REFERENCES USERS(user_id)
    ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS FREELANCER_PROFILES (
    freelancer_id INT PRIMARY KEY,
    bio TEXT,
    hourly_rate DECIMAL(8,2) DEFAULT 0.00,
    avg_rating DECIMAL(3,2) DEFAULT 0.00,

    CONSTRAINT fk_freelancer_user
    FOREIGN KEY(freelancer_id)
    REFERENCES USERS(user_id)
    ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ADMINISTRATORS (
    admin_id INT PRIMARY KEY,

    CONSTRAINT fk_admin_user
    FOREIGN KEY(admin_id)
    REFERENCES USERS(user_id)
    ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS SKILLS (
    skill_id INT AUTO_INCREMENT PRIMARY KEY,
    skill_name VARCHAR(60) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS FREELANCER_SKILLS (
    freelancer_id INT NOT NULL,
    skill_id INT NOT NULL,

    PRIMARY KEY(freelancer_id, skill_id),

    CONSTRAINT fk_fs_freelancer
    FOREIGN KEY(freelancer_id)
    REFERENCES FREELANCER_PROFILES(freelancer_id)
    ON DELETE CASCADE,

    CONSTRAINT fk_fs_skill
    FOREIGN KEY(skill_id)
    REFERENCES SKILLS(skill_id)
    ON DELETE CASCADE
);
