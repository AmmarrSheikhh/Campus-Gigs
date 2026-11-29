USE CampusGigs;
GO

IF OBJECT_ID(N'PORTFOLIO_PROJECTS', N'U') IS NULL
BEGIN
    CREATE TABLE PORTFOLIO_PROJECTS (
        project_id INT IDENTITY PRIMARY KEY,
        freelancer_id INT NOT NULL,
        title NVARCHAR(120) NOT NULL,
        description NVARCHAR(2000) NULL,
        project_url VARCHAR(300) NULL,
        tech NVARCHAR(400) NULL,
        completed_on DATE NULL,
        created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT fk_portfolio_freelancer FOREIGN KEY (freelancer_id)
            REFERENCES FREELANCER_PROFILES(freelancer_id) ON DELETE CASCADE
    );
    CREATE INDEX ix_portfolio_freelancer ON PORTFOLIO_PROJECTS(freelancer_id);
END;
GO

IF OBJECT_ID(N'REVIEWS', N'U') IS NULL
BEGIN
    CREATE TABLE REVIEWS (
        review_id INT IDENTITY PRIMARY KEY,
        gig_id INT NOT NULL,
        client_id INT NOT NULL,
        freelancer_id INT NOT NULL,
        rating INT NOT NULL,
        comment NVARCHAR(1000) NULL,
        created_at DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT uq_review_gig UNIQUE (gig_id),
        CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5),
        CONSTRAINT fk_review_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id),
        CONSTRAINT fk_review_client FOREIGN KEY (client_id) REFERENCES USERS(user_id),
        CONSTRAINT fk_review_freelancer FOREIGN KEY (freelancer_id) REFERENCES USERS(user_id)
    );
    CREATE INDEX ix_reviews_freelancer ON REVIEWS(freelancer_id);
END;
GO
